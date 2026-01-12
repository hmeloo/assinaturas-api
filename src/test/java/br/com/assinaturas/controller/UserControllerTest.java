package br.com.assinaturas.controller;

import br.com.assinaturas.dto.request.CreateUserRequest;
import br.com.assinaturas.dto.response.UserResponse;
import br.com.assinaturas.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserService userService;

    @InjectMocks
    private UserController userController;

    private UUID userId;
    private CreateUserRequest createRequest;
    private UserResponse userResponse;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        createRequest = CreateUserRequest.builder()
            .name("João Silva")
            .email("joao@example.com")
            .build();
        userResponse = UserResponse.builder()
            .id(userId)
            .name("João Silva")
            .email("joao@example.com")
            .build();
    }

    @Test
    void shouldCreateUserSuccessfully() {
        when(userService.create(any(CreateUserRequest.class))).thenReturn(userResponse);

        ResponseEntity<UserResponse> response = userController.create(createRequest);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(userId, response.getBody().getId());
        assertEquals("João Silva", response.getBody().getName());
        assertEquals("joao@example.com", response.getBody().getEmail());
        verify(userService, times(1)).create(createRequest);
    }

    @Test
    void shouldFindUserById() {
        when(userService.findById(userId)).thenReturn(userResponse);

        ResponseEntity<UserResponse> response = userController.findById(userId);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(userId, response.getBody().getId());
        verify(userService, times(1)).findById(userId);
    }

    @Test
    void shouldThrowExceptionWhenUserNotFound() {
        when(userService.findById(userId))
            .thenThrow(new br.com.assinaturas.exception.BusinessException("USER_NOT_FOUND", "User not found"));

        assertThrows(br.com.assinaturas.exception.BusinessException.class, () -> {
            userController.findById(userId);
        });

        verify(userService, times(1)).findById(userId);
    }
}

