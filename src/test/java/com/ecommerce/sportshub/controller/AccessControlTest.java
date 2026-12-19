package com.ecommerce.sportshub.controller;

import com.ecommerce.sportshub.security.SecurityConfig;
import com.ecommerce.sportshub.security.JwtUtils;
import com.ecommerce.sportshub.security.CustomUserDetailsService;
import com.ecommerce.sportshub.service.InventoryService;
import com.ecommerce.sportshub.service.interf.OrderItemService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {InventoryController.class, OrderItemController.class})
@Import(SecurityConfig.class)
class AccessControlTest {
    @Autowired MockMvc mvc;
    @MockBean InventoryService inventory;
    @MockBean OrderItemService orders;
    @MockBean JwtUtils jwt;
    @MockBean CustomUserDetailsService users;

    @Test
    void guestCanViewInventoryButCannotCheckout() throws Exception {
        when(inventory.get(1L)).thenReturn(new InventoryService.Stock(1L, 5));
        mvc.perform(get("/product/1/stock")).andExpect(status().isOk()).andExpect(jsonPath("$.available").value(5));
        mvc.perform(post("/order/create").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().is4xxClientError());
        verifyNoInteractions(orders);
    }

    @Test
    @WithMockUser(authorities = "USER")
    void customerCannotAdjustStockOrReadAdminOrders() throws Exception {
        mvc.perform(put("/product/1/stock").param("quantity", "10")).andExpect(status().isForbidden());
        mvc.perform(get("/order/filter")).andExpect(status().isForbidden());
        verifyNoInteractions(inventory, orders);
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void administratorCanAdjustStock() throws Exception {
        when(inventory.set(1L, 10)).thenReturn(new InventoryService.Stock(1L, 10));
        mvc.perform(put("/product/1/stock").param("quantity", "10"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.available").value(10));
        verify(inventory).set(1L, 10);
    }
}
