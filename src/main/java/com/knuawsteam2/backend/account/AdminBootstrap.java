package com.knuawsteam2.backend.account;

import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * 서버를 띄울 때 한 번, 설정(ADMIN_LOGIN_ID, ADMIN_PASSWORD)대로 관리자를 만들거나 비밀번호를 맞춘다.
 * 설정값이 비밀번호의 기준이다. 설정을 지워도 이미 만든 관리자는 지우지 않는다.
 * 로그에는 아이디만 남긴다.
 */
@Slf4j
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final String LOGIN_ID_UNIQUE_CONSTRAINT = "uk_admin_login_id";

    public enum Result { DISABLED, CREATED, PASSWORD_UPDATED, UNCHANGED }

    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final AdminProperties properties;

    public AdminBootstrap(AdminRepository adminRepository, PasswordEncoder passwordEncoder,
            AdminProperties properties) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        bootstrap();
    }

    // 바깥 트랜잭션을 걸지 않는다. 동시 기동으로 UNIQUE 위반이 나면 그 호출의 트랜잭션만 롤백되고,
    // 여기서는 이미 만들어진 것으로 보고 넘어간다. 바깥 트랜잭션이 있으면 rollback-only 로 표시돼 커밋이 실패한다.
    public Result bootstrap() {
        if (!properties.enabled()) {
            log.info("관리자 설정이 비어 있어 관리자를 만들지 않습니다.");
            return Result.DISABLED;
        }
        String loginId = properties.loginId();
        Admin existing = adminRepository.findByLoginId(loginId).orElse(null);
        if (existing == null) {
            try {
                adminRepository.saveAndFlush(new Admin(loginId, passwordEncoder.encode(properties.password())));
            } catch (DataIntegrityViolationException e) {
                if (isLoginIdUniqueViolation(e)) {
                    log.info("관리자 {}가 이미 만들어져 있어 넘어갑니다.", loginId);
                    return Result.UNCHANGED;
                }
                throw e;
            }
            log.info("관리자 {}를 만들었습니다.", loginId);
            return Result.CREATED;
        }
        if (passwordEncoder.matches(properties.password(), existing.getPassword())) {
            log.info("관리자 {}는 설정과 같아 그대로 둡니다.", loginId);
            return Result.UNCHANGED;
        }
        existing.changePassword(passwordEncoder.encode(properties.password()));
        adminRepository.saveAndFlush(existing);
        log.info("관리자 {}의 비밀번호를 설정값으로 바꿨습니다.", loginId);
        return Result.PASSWORD_UPDATED;
    }

    private boolean isLoginIdUniqueViolation(DataIntegrityViolationException e) {
        for (Throwable cause = e.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation) {
                return LOGIN_ID_UNIQUE_CONSTRAINT.equalsIgnoreCase(violation.getConstraintName());
            }
        }
        return false;
    }
}
