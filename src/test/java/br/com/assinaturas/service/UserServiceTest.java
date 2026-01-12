package br.com.assinaturas.service;

import br.com.assinaturas.dto.request.CreateUserRequest;
import br.com.assinaturas.dto.response.UserResponse;
import br.com.assinaturas.entity.User;
import br.com.assinaturas.exception.BusinessException;
import br.com.assinaturas.mapper.UserMapper;
import br.com.assinaturas.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserService userService;

    private UUID userId;
    private CreateUserRequest request;
    private User user;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        request = CreateUserRequest.builder()
            .name("João Silva")
            .email("joao@example.com")
            .build();

        user = User.builder()
            .id(userId)
            .name("João Silva")
            .email("joao@example.com")
            .build();
    }

    @Test
    void shouldCreateUserSuccessfully() {
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(userMapper.toEntity(request)).thenReturn(user);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(userId);
            return u;
        });
        when(userMapper.toResponse(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            return UserResponse.builder()
                .id(u.getId())
                .name(u.getName())
                .email(u.getEmail())
                .build();
        });

        UserResponse response = userService.create(request);

        assertNotNull(response);
        assertEquals(userId, response.getId());
        assertEquals("João Silva", response.getName());
        assertEquals("joao@example.com", response.getEmail());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void shouldThrowExceptionWhenEmailAlreadyExists() {
        when(userRepository.existsByEmail(request.getEmail())).thenReturn(true);

        BusinessException exception = assertThrows(BusinessException.class, () -> 
            userService.create(request));

        assertEquals("USER_ALREADY_EXISTS", exception.getCode());
        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldFindUserById() {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userMapper.toResponse(user)).thenReturn(UserResponse.builder()
            .id(userId)
            .name("João Silva")
            .email("joao@example.com")
            .build());

        UserResponse response = userService.findById(userId);

        assertNotNull(response);
        assertEquals(userId, response.getId());
        verify(userMapper).toResponse(user);
    }

    @Test
    void shouldThrowExceptionWhenUserNotFound() {
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        BusinessException exception = assertThrows(BusinessException.class, () -> 
            userService.findById(userId));

        assertEquals("USER_NOT_FOUND", exception.getCode());
        verify(userMapper, never()).toResponse(any());
    }

    @Test
    void shouldFindAllUsers() {
        User user1 = User.builder()
            .id(UUID.randomUUID())
            .name("Maria Silva")
            .email("maria@example.com")
            .build();
        User user2 = User.builder()
            .id(UUID.randomUUID())
            .name("João Santos")
            .email("joao@example.com")
            .build();

        when(userRepository.findAll()).thenReturn(List.of(user1, user2));
        when(userMapper.toResponse(user1)).thenReturn(UserResponse.builder()
            .id(user1.getId())
            .name("Maria Silva")
            .email("maria@example.com")
            .build());
        when(userMapper.toResponse(user2)).thenReturn(UserResponse.builder()
            .id(user2.getId())
            .name("João Santos")
            .email("joao@example.com")
            .build());

        List<UserResponse> response = userService.findAll();

        assertNotNull(response);
        assertEquals(2, response.size());
        assertEquals("Maria Silva", response.get(0).getName());
        assertEquals("João Santos", response.get(1).getName());
        verify(userRepository).findAll();
        verify(userMapper, times(2)).toResponse(any(User.class));
    }
}

