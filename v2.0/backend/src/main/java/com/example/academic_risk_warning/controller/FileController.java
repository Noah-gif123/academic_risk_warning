package com.example.academic_risk_warning.controller;

import com.example.academic_risk_warning.common.BizException;
import com.example.academic_risk_warning.entity.ResourceFile;
import com.example.academic_risk_warning.mapper.ResourceFileMapper;
import com.example.academic_risk_warning.security.LoginUser;
import com.example.academic_risk_warning.security.RequireRole;
import com.example.academic_risk_warning.security.UserContext;
import com.example.academic_risk_warning.service.ResourceFileService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 文件下载：登录后按 id 取文件本体（不做静态目录暴露） */
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
@RequireRole({"STUDENT", "TEACHER", "ADMIN", "COUNSELOR"})
public class FileController {

    private final ResourceFileMapper resourceMapper;
    private final ResourceFileService resourceFileService;
    private final com.example.academic_risk_warning.mapper.TeachingClassMapper classMapper;
    private final JdbcTemplate jdbc;

    @GetMapping("/{id}")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        LoginUser user = UserContext.require();
        ResourceFile f = resourceMapper.selectById(id);
        if (f == null || (f.getIsVoid() != null && f.getIsVoid() == 1)) {
            throw new BizException("文件不存在或已作废");
        }
        boolean owner = "TEACHER".equals(user.getRole()) && user.getRefId() != null
                && user.getRefId().equals(f.getUploadBy());
        // 同一课程组（同一开课实例）的老师可以互相对方上传的资料
        boolean sameOffering = false;
        if (!owner && "TEACHER".equals(user.getRole()) && user.getRefId() != null && f.getOfferingId() != null) {
            sameOffering = classMapper.selectCount(
                    com.baomidou.mybatisplus.core.toolkit.Wrappers.<com.example.academic_risk_warning.entity.TeachingClass>lambdaQuery()
                            .eq(com.example.academic_risk_warning.entity.TeachingClass::getOfferingId, f.getOfferingId())
                            .eq(com.example.academic_risk_warning.entity.TeachingClass::getTeacherId, user.getRefId())) > 0;
        }
        boolean allowed = owner || sameOffering || "ADMIN".equals(user.getRole());
        if (!allowed && "STUDENT".equals(user.getRole()) && f.getTeachingClassId() != null) {
            Integer n = jdbc.queryForObject(
                    "select count(*) from enrollment where student_id=? and teaching_class_id=?",
                    Integer.class, user.getRefId(), f.getTeachingClassId());
            allowed = n != null && n > 0;
        }
        if (!allowed && "COUNSELOR".equals(user.getRole()) && f.getTeachingClassId() != null) {
            Integer n = jdbc.queryForObject("""
                    select count(*) from counselor_class cc
                    join teaching_class_admin_class tca on tca.admin_class_id = cc.admin_class_id
                    where cc.counselor_id = ? and tca.teaching_class_id = ?
                    """, Integer.class, user.getRefId(), f.getTeachingClassId());
            allowed = n != null && n > 0;
        }
        if (!allowed) {
            throw new BizException(403, "无权下载该文件");
        }
        Resource body = new FileSystemResource(resourceFileService.resolve(f));
        String name = f.getFileName() == null ? "file" : f.getFileName();
        String encoded;
        try {
            encoded = URLEncoder.encode(name, StandardCharsets.UTF_8.name()).replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            encoded = name;
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(body);
    }
}
