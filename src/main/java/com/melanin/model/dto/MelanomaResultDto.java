package com.melanin.model.dto;

/**
 * 黑色素瘤检测结果DTO
 */
public class MelanomaResultDto {

    private boolean success;
    private String className;
    private String classNameCn;
    private double confidence;
    private double probMalignant;
    private double probBenign;
    private double inferenceTimeMs;
    private String requestId;
    private Boolean usedDetectionCrop;

    public MelanomaResultDto() {
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getClassName() {
        return className;
    }

    public void setClassName(String className) {
        this.className = className;
    }

    public String getClassNameCn() {
        return classNameCn;
    }

    public void setClassNameCn(String classNameCn) {
        this.classNameCn = classNameCn;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public double getProbMalignant() {
        return probMalignant;
    }

    public void setProbMalignant(double probMalignant) {
        this.probMalignant = probMalignant;
    }

    public double getProbBenign() {
        return probBenign;
    }

    public void setProbBenign(double probBenign) {
        this.probBenign = probBenign;
    }

    public double getInferenceTimeMs() {
        return inferenceTimeMs;
    }

    public void setInferenceTimeMs(double inferenceTimeMs) {
        this.inferenceTimeMs = inferenceTimeMs;
    }

    public String getRequestId() {
        return requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public Boolean getUsedDetectionCrop() {
        return usedDetectionCrop;
    }

    public void setUsedDetectionCrop(Boolean usedDetectionCrop) {
        this.usedDetectionCrop = usedDetectionCrop;
    }
}