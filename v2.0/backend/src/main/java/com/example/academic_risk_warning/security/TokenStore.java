package com.example.academic_risk_warning.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.academic_risk_warning.entity.Admin;
import com.example.academic_risk_warning.entity.Counselor;
import com.example.academic_risk_warning.entity.Student;
import com.example.academic_risk_warning.entity.SysAccount;
import com.example.academic_risk_warning.entity.Teacher;
import com.example.academic_risk_warning.mapper.AdminMapper;
import com.example.academic_risk_warning.mapper.CounselorMapper;
import com.example.academic_risk_warning.mapper.StudentMapper;
import com.example.academic_risk_warning.mapper.SysAccountMapper;
import com.example.academic_risk_warning.mapper.TeacherMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 令牌存储：**落库 + 内存缓存**。
 * 落库的意义：后端进程重启后已登录用户不会被踢下线（之前用纯内存 Map，一重启全员 401「未登录或登录已过期」）。
 * 单点登录：一个账号同时只保留一个有效令牌，新登录会顶掉旧令牌。
 */
@Component
@RequiredArgsConstructor
public class TokenStore {

    private final SysAccountMapper accountMapper;
    private final StudentMapper studentMapper;
    private final TeacherMapper teacherMapper;
    private final CounselorMapper counselorMapper;
    private final AdminMapper adminMapper;

    @Value("${app.auth.token-expire-hours:12}")
    private long expireHours;

    /** token → 用户（命中不必查库；注销/过期时移除） */
    private final Map<String, LoginUser> cache = new ConcurrentHashMap<>();
    private final Map<String, LocalDateTime> cacheExpiry = new ConcurrentHashMap<>();
    private final Map<Long, String> accountTokens = new ConcurrentHashMap<>();

    public String issue(LoginUser user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        LocalDateTime expireAt = LocalDateTime.now().plusHours(expireHours);
        SysAccount account = accountMapper.selectById(user.getAccountId());
        // 单点登录：同一账号的新 token 生效时，旧 token 从内存缓存中也必须立刻失效
        String previous = accountTokens.put(user.getAccountId(), token);
        if (previous != null) {
            cache.remove(previous);
            cacheExpiry.remove(previous);
        }
        if (account != null) {
            account.setToken(hash(token));
            account.setTokenExpireTime(expireAt);
            accountMapper.updateById(account);
        }
        cache.put(token, user);
        cacheExpiry.put(token, expireAt);
        return token;
    }

    public LoginUser find(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        LoginUser cached = cache.get(token);
        if (cached != null) {
            LocalDateTime exp = cacheExpiry.get(token);
            if (exp != null && exp.isBefore(LocalDateTime.now())) {
                cache.remove(token);
                cacheExpiry.remove(token);
                accountTokens.remove(cached.getAccountId(), token);
                return null;
            }
            return cached;
        }
        SysAccount account = accountMapper.selectOne(Wrappers.<SysAccount>lambdaQuery()
                .eq(SysAccount::getToken, hash(token)).last("limit 1"));
        if (account == null) {
            return null;
        }
        if (account.getTokenExpireTime() != null && account.getTokenExpireTime().isBefore(LocalDateTime.now())) {
            // 过期令牌顺手清掉库里的哈希与内存缓存，避免长期堆积
            accountMapper.update(null, Wrappers.<SysAccount>lambdaUpdate()
                    .set(SysAccount::getToken, null)
                    .set(SysAccount::getTokenExpireTime, null)
                    .eq(SysAccount::getId, account.getId()));
            cache.remove(token);
            cacheExpiry.remove(token);
            accountTokens.remove(account.getId(), token);
            return null;
        }
        if (!"ACTIVE".equals(account.getStatus())) {
            return null;
        }
        LoginUser user = LoginUser.builder()
                .accountId(account.getId())
                .loginNo(account.getLoginNo())
                .role(account.getRole())
                .realName(account.getRealName())
                .refId(resolveRefId(account))
                .build();
        cache.put(token, user);
        cacheExpiry.put(token, account.getTokenExpireTime());
        accountTokens.put(account.getId(), token);
        return user;
    }

    public void revoke(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        cache.remove(token);
        cacheExpiry.remove(token);
        SysAccount account = accountMapper.selectOne(Wrappers.<SysAccount>lambdaQuery()
                .eq(SysAccount::getToken, hash(token)).last("limit 1"));
        if (account != null) {
            accountTokens.remove(account.getId(), token);
            // updateById 会跳过 null 字段，这里用 UpdateWrapper 显式置空
            accountMapper.update(null, Wrappers.<SysAccount>lambdaUpdate()
                    .set(SysAccount::getToken, null)
                    .set(SysAccount::getTokenExpireTime, null)
                    .eq(SysAccount::getId, account.getId()));
        }
    }

    /** 库里只存 SHA-256 哈希；原始 token 只返回给浏览器。 */
    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    /** 按角色解析归属ID（student.id / teacher.id / counselor.id / admin.id） */
    private Long resolveRefId(SysAccount account) {
        Long accountId = account.getId();
        switch (account.getRole() == null ? "" : account.getRole()) {
            case "STUDENT": {
                Student s = studentMapper.selectOne(Wrappers.<Student>lambdaQuery()
                        .eq(Student::getAccountId, accountId));
                return s == null ? null : s.getId();
            }
            case "TEACHER": {
                Teacher t = teacherMapper.selectOne(Wrappers.<Teacher>lambdaQuery()
                        .eq(Teacher::getAccountId, accountId));
                return t == null ? null : t.getId();
            }
            case "COUNSELOR": {
                Counselor c = counselorMapper.selectOne(Wrappers.<Counselor>lambdaQuery()
                        .eq(Counselor::getAccountId, accountId));
                return c == null ? null : c.getId();
            }
            case "ADMIN": {
                Admin a = adminMapper.selectOne(Wrappers.<Admin>lambdaQuery()
                        .eq(Admin::getAccountId, accountId));
                return a == null ? null : a.getId();
            }
            default:
                return null;
        }
    }
}
