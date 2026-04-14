package com.melanin.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "training")
public class TrainingConfig {

    private int autoTriggerThreshold = 100;
    private int checkIntervalMs = 3600000;
    private String pythonServiceUrl = "http://127.0.0.1:8000";
    private String pythonScriptPath = "D:\\ZFile\\Melanoma detection";

    /** Windows 可设为 .venv\\Scripts\\python.exe；留空则使用 PATH 中的 python */
    private String pythonExecutable = "";

    /** 检测图片根目录（与 Java 上传目录一致），会传给 Python 环境变量 MELO_IMG_BASE */
    private String imageBaseDir = "";
    private String modelWeightsPath = "D:\\ZFile\\Melanoma detection\\predict\\resnet50_best_model.pth";
    private String incrementalWeightsDir = "D:\\ZFile\\Melanoma detection\\incremental_weights";
    private String arch = "resnet50";
    private int epochs = 5;
    private double learningRate = 1e-5;
    private int batchSize = 8;
    private double minConfidence = 0.7;
    private boolean autoDeploy = false;
}
