package com.melanin.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.melanin.config.MelanomaApiConfig;
import com.melanin.model.dto.MelanomaResultDto;
import com.melanin.service.MelanomaInferenceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

@Service
public class MelanomaInferenceServiceImpl implements MelanomaInferenceService {

    private static final Logger logger = LoggerFactory.getLogger(MelanomaInferenceServiceImpl.class);

    @Autowired
    private MelanomaApiConfig melanomaApiConfig;

    @Override
    public MelanomaResultDto analyzeImage(String absoluteFilePath) {
        logger.info("开始分析图像: {}", absoluteFilePath);

        File imageFile = new File(absoluteFilePath);
        if (!imageFile.exists()) {
            logger.error("图像文件不存在: {}", absoluteFilePath);
            MelanomaResultDto result = new MelanomaResultDto();
            result.setSuccess(false);
            return result;
        }

        try {
            byte[] imageBytes = Files.readAllBytes(imageFile.toPath());
            String base64Image = java.util.Base64.getEncoder().encodeToString(imageBytes);

            RestTemplate restTemplate = new RestTemplate();

            JSONObject requestBody = new JSONObject();
            requestBody.put("image_data", base64Image);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> entity = new HttpEntity<>(requestBody.toJSONString(), headers);

            List<String> urls = resolvePredictUrls();
            Exception lastEx = null;
            for (String apiUrl : urls) {
                try {
                    logger.info("请求算法服务: {}", apiUrl);
                    ResponseEntity<String> response = restTemplate.exchange(
                            apiUrl,
                            HttpMethod.POST,
                            entity,
                            String.class
                    );
                    if (response.getStatusCode() == HttpStatus.OK && response.getBody() != null) {
                        MelanomaResultDto parsed = parseJsonResponse(response.getBody());
                        logger.info("分析成功: url={}, className={}, confidence={}",
                                apiUrl, parsed.getClassName(), parsed.getConfidence());
                        return parsed;
                    }
                } catch (HttpClientErrorException e) {
                    if (e.getStatusCode() == HttpStatus.NOT_FOUND && urls.size() > 1) {
                        logger.warn("路径 404，尝试下一候选: {} — {}", apiUrl, e.getMessage());
                        lastEx = e;
                        continue;
                    }
                    logger.error("算法 HTTP 错误 {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
                    lastEx = e;
                    break;
                } catch (ResourceAccessException e) {
                    logger.error("无法连接算法服务（请确认已启动且端口与 melanoma-api.base-url 一致）: {}", e.getMessage());
                    MelanomaResultDto r = new MelanomaResultDto();
                    r.setSuccess(false);
                    return r;
                } catch (Exception e) {
                    logger.error("调用异常: {}", e.getMessage(), e);
                    lastEx = e;
                    break;
                }
            }
            if (lastEx != null) {
                logger.error("所有候选路径均失败", lastEx);
            }
            MelanomaResultDto result = new MelanomaResultDto();
            result.setSuccess(false);
            return result;
        } catch (IOException e) {
            logger.error("读取图像文件异常: {}", e.getMessage(), e);
            MelanomaResultDto result = new MelanomaResultDto();
            result.setSuccess(false);
            return result;
        }
    }

    /**
     * server.py 使用 /predict/base64；model_api.py 使用 /api/v1/predict/base64。
     * 未配置 predict-path 时依次尝试两者。
     */
    private List<String> resolvePredictUrls() {
        String base = melanomaApiConfig.getBaseUrl().trim().replaceAll("/+$", "");
        String configured = melanomaApiConfig.getPredictPath();
        List<String> out = new ArrayList<>();
        if (configured != null && !configured.trim().isEmpty()) {
            String p = configured.trim();
            if (!p.startsWith("/")) {
                p = "/" + p;
            }
            out.add(base + p);
            return out;
        }
        out.add(base + "/predict/base64");
        out.add(base + "/api/v1/predict/base64");
        return out;
    }

    private static MelanomaResultDto parseJsonResponse(String responseBody) {
        JSONObject jsonResponse = JSONObject.parseObject(responseBody);
        MelanomaResultDto result = new MelanomaResultDto();
        result.setSuccess(jsonResponse.getBooleanValue("success"));
        result.setClassName(jsonResponse.getString("class_name"));
        result.setClassNameCn(jsonResponse.getString("class_name_cn"));
        result.setConfidence(jsonResponse.getDoubleValue("confidence"));
        result.setProbMalignant(jsonResponse.getDoubleValue("prob_malignant"));
        result.setProbBenign(jsonResponse.getDoubleValue("prob_benign"));
        result.setInferenceTimeMs(jsonResponse.getDoubleValue("inference_time_ms"));
        result.setRequestId(jsonResponse.getString("request_id"));
        if (jsonResponse.containsKey("used_detection_crop")) {
            result.setUsedDetectionCrop(jsonResponse.getBoolean("used_detection_crop"));
        }
        return result;
    }
}
