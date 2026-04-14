package com.melanin.task;

import com.melanin.config.TrainingConfig;
import com.melanin.mapper.TrainingJobMapper;
import com.melanin.model.entity.TrainingJob;
import com.melanin.service.impl.TrainingServiceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class FeedbackMonitorTask {

    private static final Logger logger = LoggerFactory.getLogger(FeedbackMonitorTask.class);

    @Autowired
    private TrainingJobMapper trainingJobMapper;

    @Autowired
    private TrainingConfig trainingConfig;

    @Autowired
    private TrainingServiceImpl trainingService;

    @Scheduled(fixedRateString = "#{@trainingConfig.checkIntervalMs}")
    public void checkFeedbackCount() {
        logger.info("[FeedbackMonitor] 开始检查反馈数量...");

        TrainingJob runningJob = trainingJobMapper.selectRunningJob();
        if (runningJob != null) {
            logger.info("[FeedbackMonitor] 已有训练任务正在运行，跳过��查");
            return;
        }

        long untrainedCount = trainingJobMapper.countUntrainedFeedback();
        int threshold = trainingConfig.getAutoTriggerThreshold();

        logger.info("[FeedbackMonitor] 未训练反馈数: {}，阈值: {}", untrainedCount, threshold);

        if (untrainedCount >= threshold) {
            logger.info("[FeedbackMonitor] 达到阈值，自动触发训练...");
            try {
                trainingService.triggerTraining("AUTO");
            } catch (Exception e) {
                logger.error("[FeedbackMonitor] 自动触发训练失败", e);
            }
        }
    }
}
