package com.melanin.service.impl;

import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.model.dto.DetectionRecordDto;
import com.melanin.model.dto.DetectionTrendDto;
import com.melanin.model.dto.DetectionTrendDto.DetectionPoint;
import com.melanin.service.DetectionRecordService;
import com.melanin.service.DetectionTrendService;
import com.melanin.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
public class DetectionTrendServiceImpl implements DetectionTrendService {

    private static final int MIN_RECORDS_FOR_TREND = 2;

    @Resource
    private DetectionRecordService detectionRecordService;

    @Resource
    private UserService userService;

    @Override
    public DetectionTrendDto analyzeCurrentUserTrend() {
        Long userId = userService.getCurrentUserId();
        return analyzeUserTrend(userId);
    }

    @Override
    public DetectionTrendDto analyzeUserTrend(Long userId) {
        if (userId == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户ID不能为空");
        }

        List<DetectionRecordDto> records = detectionRecordService.getAllRecordsByUserId(userId);

        DetectionTrendDto dto = new DetectionTrendDto();

        if (records == null || records.isEmpty()) {
            return buildEmptyTrend(dto);
        }

        // 按时间正序排列
        records.sort((a, b) -> {
            if (a.getCreateTime() == null && b.getCreateTime() == null) return 0;
            if (a.getCreateTime() == null) return -1;
            if (b.getCreateTime() == null) return 1;
            return a.getCreateTime().compareTo(b.getCreateTime());
        });

        List<DetectionPoint> points = buildPoints(records);
        dto.setPoints(points);
        dto.setRecordCount(points.size());
        dto.setFirstRecordTime(points.get(0).getCreateTime());
        dto.setLastRecordTime(points.get(points.size() - 1).getCreateTime());

        long daySpan = Duration.between(dto.getFirstRecordTime(), dto.getLastRecordTime()).toDays();
        dto.setDaySpan(daySpan);

        // 计算趋势
        TrendResult trend = calculateTrend(points);
        dto.setTrendStatus(trend.status);
        dto.setTrendStatusText(trend.text);
        dto.setTrendStatusColor(trend.color);
        dto.setTrendScore(trend.score);
        dto.setSummary(trend.summary);

        return dto;
    }

    private DetectionTrendDto buildEmptyTrend(DetectionTrendDto dto) {
        dto.setTrendStatus("UNKNOWN");
        dto.setTrendStatusText("暂无数据");
        dto.setTrendStatusColor("unknown");
        dto.setRecordCount(0);
        dto.setSummary("暂无检测记录，请先进行皮肤检测。");
        dto.setPoints(new ArrayList<>());
        dto.setTrendScore(0.0);
        return dto;
    }

    private List<DetectionPoint> buildPoints(List<DetectionRecordDto> records) {
        List<DetectionPoint> points = new ArrayList<>();
        for (DetectionRecordDto r : records) {
            DetectionPoint p = new DetectionPoint();
            p.setId(r.getId());
            p.setCreateTime(r.getCreateTime());
            p.setImageUrl(r.getImageUrl());
            p.setDoctorAdvice(r.getDoctorAdvice());

            // 优先使用 DTO 中已有的概率字段
            if (r.getProbMalignant() != null) {
                p.setProbMalignant(r.getProbMalignant());
                p.setProbBenign(r.getProbBenign() != null ? r.getProbBenign() : 1.0 - r.getProbMalignant());
            } else {
                // 从 aiResult 文本中解析
                double probM = parseMalignantProb(r.getAiResult());
                p.setProbMalignant(probM);
                p.setProbBenign(1.0 - probM);
            }

            p.setConfidence(r.getConfidence() != null ? r.getConfidence() : p.getProbMalignant());
            p.setClassName(r.getClassName());
            p.setClassNameCn(r.getClassNameCn() != null ? r.getClassNameCn() : parseClassNameCn(r.getAiResult()));

            // 风险等级标签
            String riskLevel = classifyRisk(p.getProbMalignant());
            p.setRiskLevel(riskLevel);
            p.setRiskLevelText(RISK_LEVEL_TEXT.getOrDefault(riskLevel, "未知"));

            points.add(p);
        }
        return points;
    }

    private double parseMalignantProb(String aiResult) {
        if (aiResult == null) return 0.0;
        // 匹配各种格式: "Confidence: 0.95%", "95.00%", "(95.00%)", "Malignant (0.95)"
        String[] patterns = {
                "Confidence:\\s*([\\d.]+)\\s*%",
                "\\(([\\d.]+)%\\)",
                "Malignant.*?([\\d.]+)",
                "恶性.*?([\\d.]+)",
        };
        for (String pat : patterns) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(pat, java.util.regex.Pattern.CASE_INSENSITIVE).matcher(aiResult);
            if (m.find()) {
                try {
                    double v = Double.parseDouble(m.group(1));
                    return v > 1 ? v / 100.0 : v;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        // 回退：如果文本包含"恶性"但无法解析概率，估算为0.5以上
        if (aiResult.contains("恶性") || aiResult.contains("malignant")) {
            return 0.6;
        }
        return 0.3;
    }

    private String parseClassNameCn(String aiResult) {
        if (aiResult == null) return "未知";
        if (aiResult.contains("恶性") || aiResult.contains("malignant")) return "恶性";
        if (aiResult.contains("良性") || aiResult.contains("benign")) return "良性";
        return "未知";
    }

    private String classifyRisk(double probMalignant) {
        if (probMalignant >= 0.75) return "HIGH";
        if (probMalignant >= 0.50) return "MEDIUM";
        if (probMalignant >= 0.25) return "LOW";
        return "MINIMAL";
    }

    private static final java.util.Map<String, String> RISK_LEVEL_TEXT = new java.util.LinkedHashMap<>();
    static {
        RISK_LEVEL_TEXT.put("HIGH", "高风险");
        RISK_LEVEL_TEXT.put("MEDIUM", "中风险");
        RISK_LEVEL_TEXT.put("LOW", "低风险");
        RISK_LEVEL_TEXT.put("MINIMAL", "极低风险");
    }

    private TrendResult calculateTrend(List<DetectionPoint> points) {
        TrendResult r = new TrendResult();
        int n = points.size();

        if (n < MIN_RECORDS_FOR_TREND) {
            r.status = "UNKNOWN";
            r.text = "数据不足";
            r.color = "unknown";
            r.score = 0.0;
            r.summary = String.format("检测记录仅有 %d 次，至少需要 %d 次才能进行趋势分析。建议持续监测，定期进行检测。",
                    n, MIN_RECORDS_FOR_TREND);
            return r;
        }

        // 提取概率序列
        double[] probs = new double[n];
        for (int i = 0; i < n; i++) {
            probs[i] = points.get(i).getProbMalignant();
        }

        // 方法1: 线性回归斜率
        double slope = linearRegressionSlope(probs);

        // 方法2: 首尾对比
        int headCount = Math.min(2, n / 2);
        double headAvg = 0, tailAvg = 0;
        for (int i = 0; i < headCount; i++) headAvg += probs[i];
        for (int i = n - headCount; i < n; i++) tailAvg += probs[i];
        headAvg /= headCount;
        tailAvg /= headCount;
        double diff = tailAvg - headAvg;

        // 方法3: 趋势一致性（最近3次的变化方向）
        int consistentUp = 0, consistentDown = 0;
        if (n >= 3) {
            for (int i = n - 3; i < n - 1; i++) {
                if (probs[i + 1] > probs[i] + 0.02) consistentUp++;
                else if (probs[i + 1] < probs[i] - 0.02) consistentDown++;
            }
        }

        // 综合评分: 斜率权重0.5 + 首尾差权重0.3 + 一致性权重0.2
        double combined = (slope * 0.5 + diff * 0.3) * 10;
        if (n >= 3) {
            if (consistentUp >= 2) combined += 0.15;
            if (consistentDown >= 2) combined -= 0.15;
        }

        r.score = Math.max(-1.0, Math.min(1.0, combined));

        // 判定趋势
        double threshold = 0.08;
        if (r.score > threshold) {
            r.status = "WORSENING";
            r.text = "加重";
            r.color = "danger";
            r.summary = buildWorseningSummary(points, headAvg, tailAvg, slope);
        } else if (r.score < -threshold) {
            r.status = "IMPROVING";
            r.text = "减轻";
            r.color = "success";
            r.summary = buildImprovingSummary(points, headAvg, tailAvg, slope);
        } else {
            r.status = "STABLE";
            r.text = "稳定";
            r.color = "info";
            r.summary = buildStableSummary(points, headAvg, tailAvg, slope);
        }

        return r;
    }

    /** 线性回归斜率 */
    private double linearRegressionSlope(double[] y) {
        int n = y.length;
        if (n < 2) return 0;
        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;
        for (int i = 0; i < n; i++) {
            sumX += i;
            sumY += y[i];
            sumXY += i * y[i];
            sumX2 += i * i;
        }
        double denom = n * sumX2 - sumX * sumX;
        if (Math.abs(denom) < 1e-10) return 0;
        return (n * sumXY - sumX * sumY) / denom;
    }

    private String buildWorseningSummary(List<DetectionPoint> points, double headAvg, double tailAvg, double slope) {
        int n = points.size();
        double increase = (tailAvg - headAvg) * 100;
        LocalDateTime first = points.get(0).getCreateTime();
        LocalDateTime last = points.get(n - 1).getCreateTime();
        long days = Duration.between(first, last).toDays();
        String change = String.format("%.1f%%", increase);
        if (days > 0) {
            return String.format(
                    "检测结果显示恶性概率呈上升趋势：最近一次恶性概率 %.0f%%，相比早期 %.0f%% 上升了约 %s（斜率 %.4f）。" +
                            "从首次检测（%s）至今约 %d 天内，共完成 %d 次检测。趋势不容乐观，建议密切关注并及时就医。",
                    tailAvg * 100, headAvg * 100, change, slope,
                    first != null ? first.toLocalDate().toString() : "未知",
                    days, n);
        } else {
            return String.format(
                    "检测结果显示恶性概率呈上升趋势：最近一次恶性概率 %.0f%%，相比早期 %.0f%% 上升了约 %s（斜率 %.4f）。" +
                            "共完成 %d 次检测。趋势不容乐观，建议密切关注并及时就医。",
                    tailAvg * 100, headAvg * 100, change, slope, n);
        }
    }

    private String buildImprovingSummary(List<DetectionPoint> points, double headAvg, double tailAvg, double slope) {
        int n = points.size();
        double decrease = (headAvg - tailAvg) * 100;
        LocalDateTime first = points.get(0).getCreateTime();
        LocalDateTime last = points.get(n - 1).getCreateTime();
        long days = Duration.between(first, last).toDays();
        String change = String.format("%.1f%%", decrease);
        if (days > 0) {
            return String.format(
                    "检测结果显示恶性概率呈下降趋势：最近一次恶性概率 %.0f%%，相比早期 %.0f%% 下降了约 %s（斜率 %.4f）。" +
                            "从首次检测（%s）至今约 %d 天内，共完成 %d 次检测。趋势向好，请继续保持定期检测。",
                    tailAvg * 100, headAvg * 100, change, slope,
                    first != null ? first.toLocalDate().toString() : "未知",
                    days, n);
        } else {
            return String.format(
                    "检测结果显示恶性概率呈下降趋势：最近一次恶性概率 %.0f%%，相比早期 %.0f%% 下降了约 %s（斜率 %.4f）。" +
                            "共完成 %d 次检测。趋势向好，请继续保持定期检测。",
                    tailAvg * 100, headAvg * 100, change, slope, n);
        }
    }

    private String buildStableSummary(List<DetectionPoint> points, double headAvg, double tailAvg, double slope) {
        int n = points.size();
        LocalDateTime first = points.get(0).getCreateTime();
        LocalDateTime last = points.get(n - 1).getCreateTime();
        long days = first != null && last != null ? Duration.between(first, last).toDays() : 0;
        if (days > 0) {
            return String.format(
                    "检测结果显示病情基本稳定：近期恶性概率约 %.0f%%，与早期 %.0f%% 相比波动在正常范围内（斜率 %.4f）。" +
                            "从首次检测（%s）至今约 %d 天内，共完成 %d 次检测。请继续保持定期检测，关注任何异常变化。",
                    tailAvg * 100, headAvg * 100, slope,
                    first != null ? first.toLocalDate().toString() : "未知",
                    days, n);
        } else {
            return String.format(
                    "检测结果显示病情基本稳定：近期恶性概率约 %.0f%%，与早期 %.0f%% 相比波动在正常范围内（斜率 %.4f）。" +
                            "共完成 %d 次检测。请继续保持定期检测，关注任何异常变化。",
                    tailAvg * 100, headAvg * 100, slope, n);
        }
    }

    private static class TrendResult {
        String status;
        String text;
        String color;
        double score;
        String summary;
    }
}
