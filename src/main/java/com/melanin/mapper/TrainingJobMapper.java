package com.melanin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.melanin.model.entity.TrainingJob;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TrainingJobMapper extends BaseMapper<TrainingJob> {

    @Select("SELECT COUNT(*) FROM detection_feedback df " +
            "WHERE df.id > COALESCE(" +
            "  (SELECT last_trained_feedback_id FROM feedback_trained_flag ORDER BY id DESC LIMIT 1), 0)")
    long countUntrainedFeedback();

    @Select("SELECT MAX(version) FROM training_job WHERE status = 'COMPLETED'")
    Integer getMaxVersion();

    @Select("SELECT * FROM training_job WHERE job_id = #{jobId}")
    TrainingJob selectByJobId(String jobId);

    @Select("SELECT * FROM training_job WHERE status = 'RUNNING' ORDER BY create_time DESC LIMIT 1")
    TrainingJob selectRunningJob();
}
