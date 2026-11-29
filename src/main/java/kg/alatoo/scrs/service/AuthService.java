package kg.alatoo.scrs.service;

import kg.alatoo.scrs.dto.AuthDtos.AuthResponse;
import kg.alatoo.scrs.dto.AuthDtos.LoginRequest;
import kg.alatoo.scrs.dto.AuthDtos.RegisterRequest;
import kg.alatoo.scrs.dto.UserResponse;
import kg.alatoo.scrs.entity.User;
import kg.alatoo.scrs.entity.UserRole;
import kg.alatoo.scrs.exception.ApiException;
import kg.alatoo.scrs.repository.UserRepository;
import kg.alatoo.scrs.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists");
        }
        String studentId = StringUtils.hasText(request.studentId()) ? request.studentId().trim() : null;
        if (studentId != null && userRepository.existsByStudentId(studentId)) {
            throw ApiException.conflict("This student ID is already registered");
        }
        User user = userRepository.save(new User(email, passwordEncoder.encode(request.password()),
                request.firstName().trim(), request.lastName().trim(), studentId, UserRole.STUDENT));
        return tokenFor(user);
    }

    public AuthResponse login(LoginRequest request) {
        var auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim(), request.password()));
        return tokenFor((User) auth.getPrincipal());
    }

    private AuthResponse tokenFor(User user) {
        return new AuthResponse(jwtService.generateToken(user), jwtService.ttlSeconds(), UserResponse.from(user));
    }
}
