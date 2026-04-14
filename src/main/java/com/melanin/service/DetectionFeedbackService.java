package com.melanin.service;

import com.melanin.model.dto.DetectionFeedbackDto;

public interface DetectionFeedbackService {
    Long submit(DetectionFeedbackDto dto);
    DetectionFeedbackDto getByDetectionId(Long detectionId);
}
