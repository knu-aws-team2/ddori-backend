package com.knuawsteam2.backend.account;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final GuardianRepository guardianRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public Long signup(SignupRequest request) {
        // 같은 아이디가 이미 있으면 DuplicateLoginIdException을 던진다.
        String loginId = request.loginId();
        if (guardianRepository.existsByLoginId(loginId)) {
            throw new DuplicateLoginIdException();
        }
        // 비밀번호 원문을 해시로 바꾼다.
        String password = request.password();
        String encodedPassword = passwordEncoder.encode(password);

        // Guardian을 만들어 저장하고, 저장된 보호자의 id를 돌려준다.
        Guardian guardian = new Guardian(loginId, encodedPassword, request.name());

        try {
            // 동시 가입 요청이 있을때 -> Unique 제약을 어김 -> 중복 ID exception
            Guardian saved = guardianRepository.save(guardian);
            return saved.getId();
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateLoginIdException(e);
        }
    }
}
