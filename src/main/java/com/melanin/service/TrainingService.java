package com.melanin.service;

import com.melanin.model.entity.TrainingJob;

import java.util.List;
import java.util.Map;

public interface TrainingService {

    Map<String, Object> getTrainingStatus();

    List<TrainingJob> getTrainingHistory();

    Map<String, Object> triggerTraining(String triggerType);

    Map<String, Object> deployModel(String jobId);

    TrainingJob getTrainingJob(String jobId);
}
