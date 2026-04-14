package com.melanin.model.entity;
//检测记录
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("detection_record")
public class DetectionRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String imageUrl;
    private String aiResult;       // AI识别结果
    private String doctorAdvice;   // 医生建议
    private Integer status;        // 0未处理 1已诊断
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}