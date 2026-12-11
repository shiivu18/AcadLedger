package com.acadledger.service;

import com.acadledger.domain.entity.StudentProfile;
import com.acadledger.dto.AuthDtos.LoginRequest;
import com.acadledger.dto.AuthDtos.LoginResponse;
import com.acadledger.dto.AuthDtos.UserInfo;
import com.acadledger.repository.StudentProfileRepository;
import com.acadledger.security.JwtService;
import com.acadledger.security.UserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final StudentProfileRepository studentProfileRepository;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            StudentProfileRepository studentProfileRepository
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.studentProfileRepository = studentProfileRepository;
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password())
        );
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        String token = jwtService.generateToken(principal);
        return new LoginResponse(token, "Bearer", jwtService.getExpirationMs(), buildUserInfo(principal));
    }

    @Transactional(readOnly = true)
    public UserInfo currentUser(UserPrincipal principal) {
        return buildUserInfo(principal);
    }

    private UserInfo buildUserInfo(UserPrincipal principal) {
        Long studentId = studentProfileRepository.findByUserId(principal.getId())
                .map(StudentProfile::getId)
                .orElse(null);

        return new UserInfo(
                principal.getId(),
                principal.getEmail(),
                principal.getFullName(),
                principal.getRole().name(),
                principal.getDepartmentCode(),
                studentId
        );
    }
}
