package com.melanin.service;

import com.melanin.service.impl.TrainingServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 单独 Bean 触发训练，避免 TrainingServiceImpl 自调用导致 @Async 不生效。
 */
@Component
public class TrainingPipelineLauncher {

    @Autowired
    private TrainingServiceImpl trainingService;

    @Async
    public void launch(String jobId, int version) {
        trainingService.runTrainingPipeline(jobId, version);
    }
}
