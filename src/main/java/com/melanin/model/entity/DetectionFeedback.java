package com.melanin.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("detection_feedback")
public class DetectionFeedback {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long detectionId;
    private Long userId;
    private Integer vote;        // 1=点赞(准确) 0=点叉(不准确)
    private String comment;      // 用户可选文字说明
    private LocalDateTime createTime;
}
