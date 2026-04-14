package com.melanin.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.melanin.model.entity.Feedback;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FeedbackMapper extends BaseMapper<Feedback> {}