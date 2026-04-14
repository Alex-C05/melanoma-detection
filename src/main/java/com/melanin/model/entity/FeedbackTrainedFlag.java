package com.melanin.model.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("feedback_trained_flag")
public class FeedbackTrainedFlag {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("last_trained_feedback_id")
    private Long lastTrainedFeedbackId;

    @TableField("last_trained_time")
    private LocalDateTime lastTrainedTime;
}
