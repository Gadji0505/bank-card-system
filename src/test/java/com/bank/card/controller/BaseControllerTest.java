package com.bank.card.controller;

import com.bank.card.config.SecurityConfig;
import com.bank.card.security.JwtAuthenticationFilter;
import com.bank.card.security.JwtUtil;
import com.bank.card.security.UserDetailsServiceImpl;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;

/**
 * Base class for controller tests providing common security mocks.
 * Not instantiated directly — used as annotation template in individual tests.
 */
// Note: each @WebMvcTest controller test class must declare these MockBeans
// to satisfy SecurityConfig's dependencies. Alternatively extend this class.
public abstract class BaseControllerTest {

    @MockBean
    protected JwtUtil jwtUtil;

    @MockBean
    protected JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    protected UserDetailsServiceImpl userDetailsService;
}
