package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.KnowledgeMapper;
import com.melanin.model.dto.KnowledgeDto;
import com.melanin.model.entity.Knowledge;
import com.melanin.service.KnowledgeService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class KnowledgeServiceImpl extends ServiceImpl<KnowledgeMapper, Knowledge> implements KnowledgeService {

    @Override
    public Page<KnowledgeDto> pageList(Integer page, Integer size, String keyword) {
        Page<Knowledge> p = new Page<>(page, size);
        LambdaQueryWrapper<Knowledge> w = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(keyword)) {
            w.like(Knowledge::getTitle, keyword);
        }
        w.orderByDesc(Knowledge::getCreateTime);
        Page<Knowledge> rec = page(p, w);
        Page<KnowledgeDto> dtoPage = new Page<>(rec.getCurrent(), rec.getSize(), rec.getTotal());
        List<KnowledgeDto> list = new ArrayList<>();
        for (Knowledge k : rec.getRecords()) {
            KnowledgeDto d = new KnowledgeDto();
            BeanUtils.copyProperties(k, d);
            list.add(d);
        }
        dtoPage.setRecords(list);
        return dtoPage;
    }

    @Override
    public KnowledgeDto getById(Long id) {
        Knowledge k = super.getById(id);
        if (k == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "文章不存在");
        }
        KnowledgeDto d = new KnowledgeDto();
        BeanUtils.copyProperties(k, d);
        return d;
    }
}
