package com.project.taskmanager.service;

import com.project.taskmanager.dto.request.LoginRequest;
import com.project.taskmanager.dto.request.RegisterRequest;
import com.project.taskmanager.dto.response.LoginResponse;
import com.project.taskmanager.entity.User;
import com.project.taskmanager.exception.UserAlreadyExistsException;
import com.project.taskmanager.repository.UserRepository;
import com.project.taskmanager.util.JwtUtil;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public void register(@Valid RegisterRequest registerRequest) {
        String email = registerRequest.email().trim().toLowerCase();
        if(userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new UserAlreadyExistsException("Email already exists");
        }
        User user = User.builder()
                .name(registerRequest.name())
                .email(email)
                .password(passwordEncoder.encode(registerRequest.password()))
                .build();
        userRepository.save(user);
    }

    public LoginResponse login(@Valid LoginRequest loginRequest) {
        String email = loginRequest.email().trim().toLowerCase();
       User user = userRepository.findByEmailIgnoreCase(email)
               .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
       if(!passwordEncoder.matches(loginRequest.password(), user.getPassword())) {
           throw new BadCredentialsException("Incorrect email or password");
       }
       String token = jwtUtil.generateToken(user.getEmail());
       return new LoginResponse(
               token,
               user.getEmail(),
               user.getName()
       );
    }
}
