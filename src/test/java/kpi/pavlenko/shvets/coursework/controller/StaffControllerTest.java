package kpi.pavlenko.shvets.coursework.controller;

import kpi.pavlenko.shvets.coursework.config.SecurityConfig;
import kpi.pavlenko.shvets.coursework.entity.Role;
import kpi.pavlenko.shvets.coursework.entity.Staff;
import kpi.pavlenko.shvets.coursework.entity.User;
import kpi.pavlenko.shvets.coursework.service.NotificationService;
import kpi.pavlenko.shvets.coursework.service.StaffService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(StaffController.class)
@Import(SecurityConfig.class)
@WithMockUser(roles = {"ADMIN"})
class StaffControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private StaffService staffService;

    @MockBean
    private NotificationService notificationService;

    private Staff testStaff;

    @BeforeEach
    void setUp() {
        testStaff = Staff.builder()
                .id(1L)
                .firstName("John")
                .lastName("Doe")
                .position("Administrator")
                .isMedical(false)
                .user(User.builder().id(1L).login("john.doe").role(Role.ADMIN).build())
                .build();

        given(notificationService.count(any())).willReturn(0L);
    }

    @Test
    @WithMockUser(roles = {"DOCTOR"})
    void staffEndpoints_shouldBeForbiddenForDoctor() throws Exception {
        mockMvc.perform(get("/staff"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/staff/new").with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = {"PATIENT"})
    void staffEndpoints_shouldBeForbiddenForPatient() throws Exception {
        mockMvc.perform(get("/staff"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithAnonymousUser
    void staffEndpoints_shouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/staff"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void list_shouldReturnStaffListView() throws Exception {
        List<Staff> staffList = Collections.singletonList(testStaff);
        given(staffService.getAllStaff()).willReturn(staffList);

        mockMvc.perform(get("/staff"))
                .andExpect(status().isOk())
                .andExpect(view().name("staff/list"))
                .andExpect(model().attributeExists("staffList", "pageTitle"))
                .andExpect(model().attribute("staffList", staffList))
                .andExpect(model().attribute("pageTitle", "Персонал"));

        verify(staffService, times(1)).getAllStaff();
    }

    @Test
    void newForm_shouldReturnNewStaffForm() throws Exception {
        mockMvc.perform(get("/staff/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("staff/form"))
                .andExpect(model().attributeExists("staff", "pageTitle"))
                .andExpect(model().attribute("pageTitle", "Новий співробітник"));
    }

    @Test
    void create_shouldCreateStaffAndRedirect_whenValidData() throws Exception {
        // Given
        Staff newStaff = Staff.builder()
                .firstName("New")
                .lastName("Staff")
                .position("Receptionist")
                .isMedical(false)
                .user(User.builder().login("new.staff").build())
                .build();
        String password = "password123";

        given(staffService.create(any(Staff.class), eq(password))).willReturn(newStaff);

        mockMvc.perform(post("/staff/new").with(csrf())
                        .flashAttr("staff", newStaff)
                        .param("password", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/staff"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(staffService, times(1)).create(any(Staff.class), eq(password));
    }

    @Test
    void create_shouldHandleServiceException() throws Exception {
        Staff newStaff = Staff.builder()
                .firstName("New")
                .lastName("Staff")
                .position("Receptionist")
                .isMedical(false)
                .user(User.builder().login("existing.user").build())
                .build();
        String password = "password123";

        given(staffService.create(any(Staff.class), eq(password))).willThrow(new RuntimeException("Login already exists."));

        mockMvc.perform(post("/staff/new").with(csrf())
                        .flashAttr("staff", newStaff)
                        .param("password", password))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/staff/new"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(staffService, times(1)).create(any(Staff.class), eq(password));
    }

    @Test
    void editForm_shouldReturnEditForm_whenStaffExists() throws Exception {
        given(staffService.findById(testStaff.getId())).willReturn(testStaff);

        mockMvc.perform(get("/staff/{id}/edit", testStaff.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("staff/form"))
                .andExpect(model().attributeExists("staff", "pageTitle"))
                .andExpect(model().attribute("staff", testStaff))
                .andExpect(model().attribute("pageTitle", "Редагування: John Doe"));
    }

    @Test
    void editForm_shouldHandleStaffNotFound() {
        given(staffService.findById(anyLong())).willThrow(new RuntimeException("Staff not found."));

        Exception exception = assertThrows(Exception.class, () -> {
            mockMvc.perform(get("/staff/{id}/edit", 99L));
        });
        assertTrue(exception.getCause() instanceof RuntimeException);
    }

    @Test
    void update_shouldUpdateStaffAndRedirect() throws Exception {
        Staff updatedStaff = Staff.builder()
                .id(testStaff.getId())
                .firstName("Updated")
                .lastName("Name")
                .position("Manager")
                .isMedical(false)
                .build();

        given(staffService.update(eq(testStaff.getId()), any(Staff.class))).willReturn(updatedStaff);

        mockMvc.perform(post("/staff/{id}/edit", testStaff.getId()).with(csrf())
                        .flashAttr("staffFromForm", updatedStaff))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/staff"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(staffService, times(1)).update(eq(testStaff.getId()), any(Staff.class));
    }

    @Test
    void update_shouldHandleServiceException() {
        Staff updatedStaff = Staff.builder()
                .id(testStaff.getId())
                .firstName("Updated")
                .lastName("Name")
                .position("Manager")
                .isMedical(false)
                .build();

        given(staffService.update(eq(testStaff.getId()), any(Staff.class))).willThrow(new RuntimeException("Update failed."));

        Exception exception = assertThrows(Exception.class, () -> {
            mockMvc.perform(post("/staff/{id}/edit", testStaff.getId()).with(csrf())
                    .flashAttr("staffFromForm", updatedStaff));
        });
        assertTrue(exception.getCause() instanceof RuntimeException);
    }

    @Test
    void delete_shouldDeleteStaffAndRedirect() throws Exception {
        doNothing().when(staffService).delete(testStaff.getId());

        mockMvc.perform(post("/staff/{id}/delete", testStaff.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/staff"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(staffService, times(1)).delete(testStaff.getId());
    }

    @Test
    void delete_shouldHandleServiceException() {
        doThrow(new RuntimeException("Delete failed.")).when(staffService).delete(anyLong());

        Exception exception = assertThrows(Exception.class, () -> {
            mockMvc.perform(post("/staff/{id}/delete", 99L).with(csrf()));
        });
        assertTrue(exception.getCause() instanceof RuntimeException);
    }
}