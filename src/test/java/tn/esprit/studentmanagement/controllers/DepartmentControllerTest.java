package tn.esprit.studentmanagement.controllers;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.studentmanagement.entities.Department;
import tn.esprit.studentmanagement.entities.Student;
import tn.esprit.studentmanagement.services.IDepartmentService;

import java.util.List;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DepartmentController.class)
class DepartmentControllerTest {
    @Autowired
    private MockMvc mvc;

    @MockBean
    private IDepartmentService departmentService;

    @Test
    void createsDepartmentUsingOnlyEditableFields() throws Exception {
        Department saved = new Department();
        saved.setIdDepartment(1L);
        saved.setName("Computer Science");
        when(departmentService.saveDepartment(any(Department.class))).thenReturn(saved);

        mvc.perform(post("/Department/createDepartment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "idDepartment": 99,
                      "name": "Computer Science",
                      "location": "Building A",
                      "phone": "70123456",
                      "head": "Test Head",
                      "students": []
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.idDepartment").value(1));

        ArgumentCaptor<Department> submitted = ArgumentCaptor.forClass(Department.class);
        verify(departmentService).saveDepartment(submitted.capture());
        Department department = submitted.getValue();
        assertThat(department.getIdDepartment()).isNull();
        assertThat(department.getStudents()).isNull();
        assertThat(department.getName()).isEqualTo("Computer Science");
        assertThat(department.getLocation()).isEqualTo("Building A");
        assertThat(department.getPhone()).isEqualTo("70123456");
        assertThat(department.getHead()).isEqualTo("Test Head");
    }

    @Test
    void updatesExistingDepartmentAndPreservesItsStudents() throws Exception {
        Department existing = new Department();
        existing.setIdDepartment(1L);
        existing.setLocation("Building A");
        List<Student> students = List.of(new Student());
        existing.setStudents(students);
        when(departmentService.getDepartmentById(1L)).thenReturn(existing);
        when(departmentService.saveDepartment(existing)).thenReturn(existing);

        mvc.perform(put("/Department/updateDepartment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "idDepartment": 1,
                      "name": "Engineering",
                      "location": "Building B",
                      "phone": "70987654",
                      "head": "New Head",
                      "students": []
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.idDepartment").value(1))
            .andExpect(jsonPath("$.name").value("Engineering"))
            .andExpect(jsonPath("$.location").value("Building B"))
            .andExpect(jsonPath("$.phone").value("70987654"))
            .andExpect(jsonPath("$.head").value("New Head"))
            .andExpect(jsonPath("$.students.length()").value(1));

        verify(departmentService).saveDepartment(existing);
        assertThat(existing.getStudents()).isSameAs(students);
    }

    @Test
    void returnsBadRequestWhenUpdateOmitsDepartmentId() throws Exception {
        mvc.perform(put("/Department/updateDepartment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"location": "Building B"}
                    """))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(departmentService);
    }

    @Test
    void returnsNotFoundWhenUpdatingUnknownDepartment() throws Exception {
        when(departmentService.getDepartmentById(99L)).thenThrow(new NoSuchElementException());

        mvc.perform(put("/Department/updateDepartment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"idDepartment": 99, "location": "Building B"}
                    """))
            .andExpect(status().isNotFound());

        verify(departmentService).getDepartmentById(99L);
        verifyNoMoreInteractions(departmentService);
    }
}
