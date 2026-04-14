package com.melanin.service;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.melanin.model.dto.MedicalRecordDto;
import com.melanin.model.entity.MedicalRecord;

public interface MedicalRecordService extends IService<MedicalRecord> {
    Page<MedicalRecordDto> getPatientRecords(Integer page, Integer size, Long userId);

    Page<MedicalRecordDto> listMine(Integer page, Integer size);

    void addDoctorAdvice(Long recordId, String advice);
}