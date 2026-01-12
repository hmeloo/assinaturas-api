package br.com.assinaturas.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestIdFilterTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private RequestIdFilter requestIdFilter;

    @BeforeEach
    void setUp() {
        MDC.clear();
    }

    @Test
    void shouldGenerateRequestIdWhenNotPresent() throws ServletException, IOException {
        when(request.getHeader("X-Request-Id")).thenReturn(null);
        
        doAnswer(invocation -> {
            assertNotNull(MDC.get("requestId"));
            return null;
        }).when(filterChain).doFilter(request, response);

        requestIdFilter.doFilterInternal(request, response, filterChain);

        verify(response).setHeader(eq("X-Request-Id"), anyString());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldUseExistingRequestIdFromHeader() throws ServletException, IOException {
        String existingRequestId = "existing-request-id-123";
        when(request.getHeader("X-Request-Id")).thenReturn(existingRequestId);
        
        doAnswer(invocation -> {
            assertEquals(existingRequestId, MDC.get("requestId"));
            return null;
        }).when(filterChain).doFilter(request, response);

        requestIdFilter.doFilterInternal(request, response, filterChain);

        verify(response).setHeader("X-Request-Id", existingRequestId);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldSetRequestIdInResponse() throws ServletException, IOException {
        String requestId = "test-request-id";
        when(request.getHeader("X-Request-Id")).thenReturn(requestId);

        requestIdFilter.doFilterInternal(request, response, filterChain);

        verify(response).setHeader("X-Request-Id", requestId);
    }

    @Test
    void shouldPutRequestIdInMDC() throws ServletException, IOException {
        String requestId = "test-request-id";
        when(request.getHeader("X-Request-Id")).thenReturn(requestId);
        
        doAnswer(invocation -> {
            assertEquals(requestId, MDC.get("requestId"));
            return null;
        }).when(filterChain).doFilter(request, response);

        requestIdFilter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldRemoveRequestIdFromMDCAfterRequest() throws ServletException, IOException {
        when(request.getHeader("X-Request-Id")).thenReturn(null);

        requestIdFilter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertNull(MDC.get("requestId"));
    }

    @Test
    void shouldGenerateNewRequestIdWhenHeaderIsBlank() throws ServletException, IOException {
        when(request.getHeader("X-Request-Id")).thenReturn("   ");
        
        doAnswer(invocation -> {
            assertNotNull(MDC.get("requestId"));
            assertFalse(MDC.get("requestId").trim().isEmpty());
            return null;
        }).when(filterChain).doFilter(request, response);

        requestIdFilter.doFilterInternal(request, response, filterChain);

        verify(response).setHeader(eq("X-Request-Id"), anyString());
    }

    @Test
    void shouldHandleExceptionInFilterChain() throws ServletException, IOException {
        when(request.getHeader("X-Request-Id")).thenReturn(null);
        doThrow(new RuntimeException("Filter chain error")).when(filterChain).doFilter(request, response);

        assertThrows(RuntimeException.class, () -> {
            requestIdFilter.doFilterInternal(request, response, filterChain);
        });

        assertNull(MDC.get("requestId"));
    }
}

