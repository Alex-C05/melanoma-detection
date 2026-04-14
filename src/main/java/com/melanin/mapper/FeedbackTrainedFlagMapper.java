package com.melanin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.melanin.model.entity.FeedbackTrainedFlag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FeedbackTrainedFlagMapper extends BaseMapper<FeedbackTrainedFlag> {

    @Select("SELECT last_trained_feedback_id FROM feedback_trained_flag ORDER BY id DESC LIMIT 1")
    Long getLastTrainedFeedbackId();
}
