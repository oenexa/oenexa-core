package org.oenexa.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.config.SecurityConstants;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.io.IOException;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JwtAuthenticationFilter BDD Test Suite")
class JwtAuthenticationFilterTest {

    private JwtTokenProvider tokenProvider;
    private UserDetailsService userDetailsService;
    private JwtAuthenticationFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private CountFilterChain filterChain;

    static class CountFilterChain implements FilterChain {
        int callCount = 0;

        @Override
        public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse) {
            callCount++;
        }
    }

    @BeforeEach
    void setUp() {
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("923d838b93992b8d0300a6e031e42c23576311a3d90f23b7b590e8c1874989e2");
        jwtProperties.setAccessTokenExpiration(900000);
        tokenProvider = new JwtTokenProvider(jwtProperties);

        userDetailsService = username -> {
            if ("deleted@oenexa.io".equals(username)) {
                throw new UsernameNotFoundException("User not found");
            }
            return new User(username, "password", Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")));
        };
        filter = new JwtAuthenticationFilter(tokenProvider, userDetailsService);

        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        filterChain = new CountFilterChain();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Given valid Bearer JWT header, When doFilterInternal is executed, Then authentication context is populated and chain proceeds")
    void testDoFilterInternal_ValidToken() throws ServletException, IOException {
        // Given: real signed JWT token for trader@oenexa.io
        UserPrincipal principal = UserPrincipal.builder()
                .id(1L)
                .uuid("uuid-101")
                .email("trader@oenexa.io")
                .build();
        String token = tokenProvider.generateAccessToken(principal);
        request.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + token);

        // When: filter executes
        filter.doFilterInternal(request, response, filterChain);

        // Then: authentication context established and chain continued
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("trader@oenexa.io", ((UserDetails) auth.getPrincipal()).getUsername());
        assertEquals(1, filterChain.callCount);
    }

    @Test
    @DisplayName("Given invalid Bearer JWT header, When doFilterInternal is executed, Then authentication context is skipped and chain proceeds")
    void testDoFilterInternal_InvalidToken() throws ServletException, IOException {
        // Given: request with invalid token string
        String token = "invalid.tampered.token";
        request.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + token);

        // When: filter executes
        filter.doFilterInternal(request, response, filterChain);

        // Then: authentication is null and filter chain proceeds
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(1, filterChain.callCount);
    }

    @Test
    @DisplayName("Given missing or non-Bearer authorization header, When doFilterInternal is executed, Then authentication is bypassed and chain proceeds")
    void testDoFilterInternal_NoBearerHeader() throws ServletException, IOException {
        // Given: null header
        // When: filter executes
        filter.doFilterInternal(request, response, filterChain);

        // Then: authentication remains null
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(1, filterChain.callCount);

        // Given: Basic auth header instead of Bearer
        request.addHeader(SecurityConstants.HEADER_STRING, "Basic dXNlcjpwYXNz");

        // When: filter executes again
        filter.doFilterInternal(request, response, filterChain);

        // Then: chain executed second time
        assertEquals(2, filterChain.callCount);
    }

    @Test
    @DisplayName("Given userDetailsService throws Exception on token lookup, When doFilterInternal is executed, Then error is caught and chain continues")
    void testDoFilterInternal_ExceptionHandled() throws ServletException, IOException {
        // Given: valid token for deleted user that triggers UsernameNotFoundException
        UserPrincipal principal = UserPrincipal.builder()
                .id(999L)
                .uuid("uuid-deleted")
                .email("deleted@oenexa.io")
                .build();
        String token = tokenProvider.generateAccessToken(principal);
        request.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + token);

        // When: filter executes
        filter.doFilterInternal(request, response, filterChain);

        // Then: security context is empty and filter chain continues safely
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(1, filterChain.callCount);
    }
}
