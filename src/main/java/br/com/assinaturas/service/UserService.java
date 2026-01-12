package br.com.assinaturas.service;

import br.com.assinaturas.dto.request.CreateUserRequest;
import br.com.assinaturas.dto.response.UserResponse;
import br.com.assinaturas.entity.User;
import br.com.assinaturas.exception.BusinessException;
import br.com.assinaturas.exception.ErrorMessages;
import br.com.assinaturas.mapper.UserMapper;
import br.com.assinaturas.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;

    @Transactional
    public UserResponse create(CreateUserRequest request) {
        log.info("Criando usuário com email: {}", request.getEmail());

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new BusinessException("USER_ALREADY_EXISTS", ErrorMessages.USER_ALREADY_EXISTS);
        }

        User user = userMapper.toEntity(request);
        user = userRepository.save(user);

        log.info("Usuário criado com sucesso: {}", user.getId());
        return userMapper.toResponse(user);
    }

    public UserResponse findById(UUID id) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new BusinessException("USER_NOT_FOUND", ErrorMessages.USER_NOT_FOUND));
        return userMapper.toResponse(user);
    }

    public List<UserResponse> findAll() {
        return userRepository.findAll().stream()
            .map(userMapper::toResponse)
            .toList();
    }
}

