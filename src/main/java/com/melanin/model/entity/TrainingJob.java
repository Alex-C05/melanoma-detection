package com.melanin.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("training_job")
public class TrainingJob {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("job_id")
    private String jobId;

    private String status;

    @TableField("trigger_type")
    private String triggerType;

    @TableField("feedback_count")
    private Integer feedbackCount;

    private String arch;

    private Integer version;

    @TableField("best_f1")
    private Double bestF1;

    @TableField("best_accuracy")
    private Double bestAccuracy;

    @TableField("precision_")
    private Double precision;

    @TableField("recall_")
    private Double recall;

    @TableField("model_path")
    private String modelPath;

    @TableField("report_json")
    private String reportJson;

    @TableField("started_at")
    private LocalDateTime startedAt;

    @TableField("completed_at")
    private LocalDateTime completedAt;

    @TableField("error_message")
    private String errorMessage;

    @TableField("create_time")
    private LocalDateTime createTime;

    @TableField(exist = false)
    private String logContent;

    @TableField(exist = false)
    private Integer currentEpoch;

    @TableField(exist = false)
    private Integer totalEpochs;
}
