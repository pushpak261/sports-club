package com.ecommerce.sportshub.service.impl;

import com.ecommerce.sportshub.dto.UserDto;
import com.ecommerce.sportshub.entity.User;
import com.ecommerce.sportshub.enums.UserRole;
import com.ecommerce.sportshub.mapper.EntityDtoMapper;
import com.ecommerce.sportshub.repository.UserRepo;
import com.ecommerce.sportshub.security.JwtUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RegistrationTest {
    @Test
    void publicRegistrationCannotGrantAdminAuthority() {
        var users = mock(UserRepo.class);
        var encoder = mock(PasswordEncoder.class);
        when(encoder.encode("test-password")).thenReturn("encoded-test-password");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new UserServiceImpl(users, encoder, mock(JwtUtils.class), new EntityDtoMapper());
        var request = new UserDto();
        request.setName("Test Customer");
        request.setEmail("customer@example.test");
        request.setPhoneNumber("0000000000");
        request.setPassword("test-password");
        request.setRole("ADMIN");
        var response = service.registerUser(request);
        var saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertEquals(UserRole.USER, saved.getValue().getRole());
        assertEquals("encoded-test-password", saved.getValue().getPassword());
        assertEquals("USER", response.getUser().getRole());
        assertNull(response.getUser().getPassword());
    }
}
