package com.melanin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.melanin.model.entity.DetectionFeedback;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DetectionFeedbackMapper extends BaseMapper<DetectionFeedback> {

    @Select("SELECT * FROM detection_feedback WHERE detection_id = #{detectionId} LIMIT 1")
    DetectionFeedback selectByDetectionId(Long detectionId);
}
