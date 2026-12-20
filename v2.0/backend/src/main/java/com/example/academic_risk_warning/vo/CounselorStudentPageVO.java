package com.example.academic_risk_warning.vo;

import lombok.Data;

import java.util.List;

/** 辅导员学生名单分页 */
@Data
public class CounselorStudentPageVO {
    private List<CounselorStudentVO> items;
    private Integer total;
    private Integer page;
    private Integer size;
    private Integer pages;
}
