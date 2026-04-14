package com.melanin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 黑色素瘤检测API配置
 */
@Configuration
@ConfigurationProperties(prefix = "melanoma-api")
public class MelanomaApiConfig {

    private String baseUrl = "http://127.0.0.1:8000";
    /** 留空则依次尝试 /predict/base64（server.py）与 /api/v1/predict/base64（model_api.py） */
    private String predictPath = "";
    private int connectTimeout = 30000;
    private int socketTimeout = 60000;

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getPredictPath() {
        return predictPath;
    }

    public void setPredictPath(String predictPath) {
        this.predictPath = predictPath;
    }

    public int getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(int connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public int getSocketTimeout() {
        return socketTimeout;
    }

    public void setSocketTimeout(int socketTimeout) {
        this.socketTimeout = socketTimeout;
    }
}