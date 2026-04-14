package com.melanin.service;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.melanin.model.dto.KnowledgeDto;
import com.melanin.model.entity.Knowledge;

public interface KnowledgeService extends IService<Knowledge> {
    Page<KnowledgeDto> pageList(Integer page, Integer size, String keyword);
    KnowledgeDto getById(Long id);
}