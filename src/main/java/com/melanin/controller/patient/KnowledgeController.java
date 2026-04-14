package com.melanin.controller.patient;
//知识科普接口
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.KnowledgeDto;
import com.melanin.service.KnowledgeService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 疾病知识科普接口
 */
@RestController
@RequestMapping("/knowledge")
@Slf4j
public class KnowledgeController {

    @Resource
    private KnowledgeService knowledgeService;

    /**
     * 分页查询科普文章列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询科普列表")
    public BaseResponse<Page<KnowledgeDto>> getList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword) {
        Page<KnowledgeDto> pageInfo = knowledgeService.pageList(page, pageSize, keyword);
        return ResultUtils.success(pageInfo);
    }

    /**
     * 查询单篇科普详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "查询科普详情")
    public BaseResponse<KnowledgeDto> getDetail(@PathVariable Long id) {
        KnowledgeDto dto = knowledgeService.getById(id);
        return ResultUtils.success(dto);
    }
}