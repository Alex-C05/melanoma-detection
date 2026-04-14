package com.melanin.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.melanin.config.TrainingConfig;
import com.melanin.mapper.DetectionFeedbackMapper;
import com.melanin.mapper.FeedbackTrainedFlagMapper;
import com.melanin.mapper.TrainingJobMapper;
import com.melanin.model.entity.DetectionFeedback;
import com.melanin.model.entity.FeedbackTrainedFlag;
import com.melanin.model.entity.TrainingJob;
import com.melanin.service.TrainingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.melanin.service.TrainingPipelineLauncher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

@Service
public class TrainingServiceImpl implements TrainingService {

    private static final Logger logger = LoggerFactory.getLogger(TrainingServiceImpl.class);

    @Autowired
    private TrainingJobMapper trainingJobMapper;

    @Autowired
    private FeedbackTrainedFlagMapper feedbackTrainedFlagMapper;

    @Autowired
    private DetectionFeedbackMapper detectionFeedbackMapper;

    @Autowired
    private TrainingConfig trainingConfig;

    @Autowired
    @Lazy
    private TrainingPipelineLauncher trainingPipelineLauncher;

    @Value("${app.upload-dir:uploads}")
    private String appUploadDir;

    private final Map<String, Process> runningProcesses = new ConcurrentHashMap<>();
    private final Map<String, List<String>> jobLogs = new ConcurrentHashMap<>();

    @Override
    public Map<String, Object> getTrainingStatus() {
        Map<String, Object> status = new HashMap<>();

        TrainingJob runningJob = trainingJobMapper.selectRunningJob();
        Long lastTrainedId = feedbackTrainedFlagMapper.getLastTrainedFeedbackId();
        long untrainedFeedbackCount = trainingJobMapper.countUntrainedFeedback();
        Integer maxVersion = trainingJobMapper.getMaxVersion();

        status.put("currentJob", runningJob);
        status.put("untrainedFeedbackCount", untrainedFeedbackCount);
        status.put("totalFeedbackCount", detectionFeedbackMapper.selectCount(null));
        status.put("autoTriggerThreshold", trainingConfig.getAutoTriggerThreshold());
        status.put("canAutoTrigger", untrainedFeedbackCount >= trainingConfig.getAutoTriggerThreshold());
        status.put("lastTrainedFeedbackId", lastTrainedId != null ? lastTrainedId : 0L);
        status.put("lastTrainedVersion", maxVersion != null ? maxVersion : 0);
        status.put("arch", trainingConfig.getArch());
        status.put("canTriggerManually", runningJob == null && untrainedFeedbackCount >= 5);

        if (runningJob != null) {
            status.put("logLines", jobLogs.getOrDefault(runningJob.getJobId(), new ArrayList<>()));
        }

        return status;
    }

    @Override
    public List<TrainingJob> getTrainingHistory() {
        return trainingJobMapper.selectList(
            new LambdaQueryWrapper<TrainingJob>()
                .orderByDesc(TrainingJob::getCreateTime)
                .last("LIMIT 50")
        );
    }

    @Override
    @Transactional
    public Map<String, Object> triggerTraining(String triggerType) {
        Map<String, Object> result = new HashMap<>();

        TrainingJob existingJob = trainingJobMapper.selectRunningJob();
        if (existingJob != null) {
            result.put("success", false);
            result.put("message", "已有训练任务正在运行，jobId: " + existingJob.getJobId());
            return result;
        }

        long untrainedCount = trainingJobMapper.countUntrainedFeedback();
        if (untrainedCount < 5) {
            result.put("success", false);
            result.put("message", "反馈数据不足，至少需要 5 条，当前仅有 " + untrainedCount + " 条");
            return result;
        }

        Integer maxVersion = trainingJobMapper.getMaxVersion();
        int newVersion = (maxVersion != null ? maxVersion : 0) + 1;
        String jobId = UUID.randomUUID().toString();

        TrainingJob job = new TrainingJob();
        job.setJobId(jobId);
        job.setStatus("RUNNING");
        job.setTriggerType(triggerType != null ? triggerType : "MANUAL");
        job.setFeedbackCount((int) untrainedCount);
        job.setArch(trainingConfig.getArch());
        job.setVersion(newVersion);
        job.setStartedAt(LocalDateTime.now());
        job.setCreateTime(LocalDateTime.now());
        trainingJobMapper.insert(job);

        jobLogs.put(jobId, new CopyOnWriteArrayList<>());
        appendLog(jobId, "训练任务已启动，jobId: " + jobId);
        appendLog(jobId, "使用 " + untrainedCount + " 条反馈数据进行增量训练...");

        trainingPipelineLauncher.launch(jobId, newVersion);

        result.put("success", true);
        result.put("jobId", jobId);
        result.put("version", newVersion);
        result.put("feedbackCount", untrainedCount);
        result.put("message", "训练任务已启动");
        return result;
    }

    public void runTrainingPipeline(String jobId, int version) {
        Path scriptDir = Paths.get(trainingConfig.getPythonScriptPath());
        Path pipelineScript = scriptDir.resolve("training_pipeline.py");

        if (!Files.exists(pipelineScript)) {
            completeWithError(jobId, "找不到训练管道脚本: " + pipelineScript);
            return;
        }

        String py = trainingConfig.getPythonExecutable();
        if (py == null || py.trim().isEmpty()) {
            py = "python";
        }

        ProcessBuilder pb = new ProcessBuilder(
            py,
            pipelineScript.toString(),
            "--arch", trainingConfig.getArch(),
            "--min-confidence", String.valueOf(trainingConfig.getMinConfidence()),
            "--epochs", String.valueOf(trainingConfig.getEpochs()),
            "--lr", String.valueOf(trainingConfig.getLearningRate()),
            "--batch-size", String.valueOf(trainingConfig.getBatchSize()),
            "--version", String.valueOf(version),
            "--job-id", jobId
        );
        pb.directory(scriptDir.toFile());
        pb.redirectErrorStream(true);

        Path imgBase = resolveImageBaseDir();
        if (imgBase != null) {
            pb.environment().put("MELO_IMG_BASE", imgBase.toString());
        }

        try {
            Process process = pb.start();
            runningProcesses.put(jobId, process);

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), "utf-8"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    appendLog(jobId, line);
                    parseAndUpdateProgress(jobId, line, version);
                }
            }

            int exitCode = process.waitFor();
            runningProcesses.remove(jobId);

            if (exitCode == 0) {
                completeSuccessfully(jobId, version);
            } else {
                completeWithError(jobId, "训练进程异常退出，退出码: " + exitCode);
            }
        } catch (Exception e) {
            logger.error("训练进程启动失败: " + jobId, e);
            completeWithError(jobId, "训练进程启动失败: " + e.getMessage());
        }
    }

    private Path resolveImageBaseDir() {
        String configured = trainingConfig.getImageBaseDir();
        if (configured != null && !configured.trim().isEmpty()) {
            return Paths.get(configured).toAbsolutePath().normalize();
        }
        return Paths.get(appUploadDir).toAbsolutePath().normalize();
    }

    private void parseAndUpdateProgress(String jobId, String line, int version) {
        try {
            if (line.contains("[Epoch") && line.contains("/")) {
                TrainingJob job = trainingJobMapper.selectByJobId(jobId);
                if (job != null) {
                    String[] parts = line.split("\\s+");
                    for (int i = 0; i < parts.length; i++) {
                        if (parts[i].equals("Epoch") && i + 1 < parts.length) {
                            String epochStr = parts[i + 1];
                            if (epochStr.contains("/")) {
                                epochStr = epochStr.split("/")[0];
                            }
                            job.setCurrentEpoch(Integer.parseInt(epochStr));
                            job.setTotalEpochs(trainingConfig.getEpochs());
                            trainingJobMapper.updateById(job);
                            break;
                        }
                    }
                }
            }
        } catch (Exception e) {
            logger.debug("解析训练进度失败: " + line);
        }
    }

    @Transactional
    private void completeSuccessfully(String jobId, int version) {
        appendLog(jobId, "训练完成！");

        TrainingJob job = trainingJobMapper.selectByJobId(jobId);
        if (job == null) return;

        Path modelPath = Paths.get(trainingConfig.getIncrementalWeightsDir())
                .resolve(trainingConfig.getArch() + "_feedback_v" + version + ".pth");

        boolean hasModel = Files.exists(modelPath);
        if (hasModel) {
            job.setModelPath(modelPath.toString());
            appendLog(jobId, "模型已保存: " + modelPath);
        } else {
            appendLog(jobId, "警告: 模型文件未找到: " + modelPath);
        }

        Path reportPath = Paths.get(trainingConfig.getIncrementalWeightsDir())
                .resolve("eval_report_v" + version + ".json");
        boolean hasReport = Files.exists(reportPath);
        if (hasReport) {
            try {
                String reportJson = new String(Files.readAllBytes(reportPath), "utf-8");
                job.setReportJson(reportJson);

                JSONObject report = JSON.parseObject(reportJson);
                if (report != null) {
                    JSONObject metrics = report.getJSONObject("best_metrics");
                    if (metrics != null) {
                        job.setBestF1(metrics.getDouble("f1"));
                        job.setBestAccuracy(metrics.getDouble("accuracy"));
                        job.setPrecision(metrics.getDouble("precision"));
                        job.setRecall(metrics.getDouble("recall"));
                    }
                }
            } catch (Exception e) {
                logger.warn("读取评估报告失败: " + reportPath, e);
            }
        }

        if (!hasModel && !hasReport) {
            job.setStatus("FAILED");
            job.setErrorMessage(composeErrorWithLogTail(jobId,
                    "进程正常结束但未生成模型与评估报告，常见原因：Python 环境/依赖错误、GPU/内存不足或导出样本为 0"));
            job.setCompletedAt(LocalDateTime.now());
            trainingJobMapper.updateById(job);
            return;
        }

        job.setStatus("COMPLETED");
        job.setCompletedAt(LocalDateTime.now());
        trainingJobMapper.updateById(job);

        Long lastId = detectionFeedbackMapper.selectList(
                new LambdaQueryWrapper<DetectionFeedback>()
                        .orderByDesc(DetectionFeedback::getId)
                        .last("LIMIT 1")
        ).stream().findFirst().map(DetectionFeedback::getId).orElse(0L);

        FeedbackTrainedFlag flag = new FeedbackTrainedFlag();
        flag.setLastTrainedFeedbackId(lastId);
        flag.setLastTrainedTime(LocalDateTime.now());
        feedbackTrainedFlagMapper.insert(flag);

        appendLog(jobId, "反馈数据标记完成");
        appendLog(jobId, "最终结果: F1=" + job.getBestF1() + " Accuracy=" + job.getBestAccuracy());

        if (trainingConfig.isAutoDeploy() && job.getBestF1() != null && job.getBestF1() > 0) {
            deployModel(jobId);
        }
    }

    @Transactional
    private void completeWithError(String jobId, String errorMsg) {
        appendLog(jobId, "训练失败: " + errorMsg);

        TrainingJob job = trainingJobMapper.selectByJobId(jobId);
        if (job != null) {
            job.setStatus("FAILED");
            job.setErrorMessage(composeErrorWithLogTail(jobId, errorMsg));
            job.setCompletedAt(LocalDateTime.now());
            trainingJobMapper.updateById(job);
        }
    }

    private String composeErrorWithLogTail(String jobId, String errorMsg) {
        List<String> logs = jobLogs.getOrDefault(jobId, Collections.emptyList());
        if (logs.isEmpty()) {
            return errorMsg;
        }
        int from = Math.max(0, logs.size() - 80);
        String tail = String.join("\n", logs.subList(from, logs.size()));
        return errorMsg + "\n\n--- 最近日志（便于排查）---\n" + tail;
    }

    @Override
    @Transactional
    public Map<String, Object> deployModel(String jobId) {
        Map<String, Object> result = new HashMap<>();

        TrainingJob job = trainingJobMapper.selectByJobId(jobId);
        if (job == null) {
            result.put("success", false);
            result.put("message", "训练任务不存在: " + jobId);
            return result;
        }

        if (!"COMPLETED".equals(job.getStatus())) {
            result.put("success", false);
            result.put("message", "训练任务未完成，无法部署，当前状态: " + job.getStatus());
            return result;
        }

        if (job.getModelPath() == null || !Files.exists(Paths.get(job.getModelPath()))) {
            result.put("success", false);
            result.put("message", "模型文件不存在: " + job.getModelPath());
            return result;
        }

        try {
            Path source = Paths.get(job.getModelPath());
            Path target = Paths.get(trainingConfig.getModelWeightsPath());

            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);

            String reloadUrl = trainingConfig.getPythonServiceUrl() + "/training/reload";
            RestTemplate rt = new RestTemplate();
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>("{}", headers);

            try {
                ResponseEntity<String> resp = rt.exchange(reloadUrl, HttpMethod.POST, entity, String.class);
                appendLog(jobId, "模型热重载响应: " + resp.getBody());
            } catch (Exception e) {
                logger.warn("模型热重载通知失败（Python服务可能未实现热重载）: " + e.getMessage());
            }

            result.put("success", true);
            result.put("message", "模型部署成功，版本: " + job.getVersion() + "，已复制到: " + target);
            result.put("modelPath", target.toString());
            result.put("version", job.getVersion());
        } catch (Exception e) {
            logger.error("模型部署失败: " + jobId, e);
            result.put("success", false);
            result.put("message", "模型部署失败: " + e.getMessage());
        }

        return result;
    }

    @Override
    public TrainingJob getTrainingJob(String jobId) {
        TrainingJob job = trainingJobMapper.selectByJobId(jobId);
        if (job != null) {
            job.setLogContent(String.join("\n", jobLogs.getOrDefault(jobId, new ArrayList<>())));
        }
        return job;
    }

    private void appendLog(String jobId, String line) {
        List<String> logs = jobLogs.computeIfAbsent(jobId, k -> new CopyOnWriteArrayList<>());
        String ts = java.time.LocalDateTime.now().toString().substring(11, 19);
        logs.add("[" + ts + "] " + line);
        if (logs.size() > 2000) {
            logs.subList(0, logs.size() - 2000).clear();
        }
    }
}
