package tn.esprit.studentmanagement.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tn.esprit.studentmanagement.entities.Department;
import tn.esprit.studentmanagement.entities.Student;
import tn.esprit.studentmanagement.repositories.DepartmentRepository;
import tn.esprit.studentmanagement.services.IStudentService;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StudentController.class)
class StudentControllerTest {
    @Autowired
    private MockMvc mvc;

    @MockBean
    private IStudentService studentService;

    @MockBean
    private DepartmentRepository departmentRepository;

    @Test
    void createsStudentWithExistingDepartment() throws Exception {
        Department department = new Department();
        department.setIdDepartment(2L);
        when(departmentRepository.findById(2L)).thenReturn(Optional.of(department));
        when(studentService.saveStudent(any(Student.class))).thenAnswer(invocation -> {
            Student student = invocation.getArgument(0);
            assertThat(student.getIdStudent()).isNull();
            assertThat(student.getDepartment()).isSameAs(department);
            student.setIdStudent(1L);
            return student;
        });

        mvc.perform(post("/students/createStudent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "idStudent": 99,
                      "firstName": "Test",
                      "lastName": "Student",
                      "email": "student@example.com",
                      "phone": "70123456",
                      "dateOfBirth": "2004-05-14",
                      "address": "Building A",
                      "department": {"idDepartment": 2}
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.idStudent").value(1))
            .andExpect(jsonPath("$.firstName").value("Test"))
            .andExpect(jsonPath("$.lastName").value("Student"))
            .andExpect(jsonPath("$.email").value("student@example.com"))
            .andExpect(jsonPath("$.phone").value("70123456"))
            .andExpect(jsonPath("$.dateOfBirth").value("2004-05-14"))
            .andExpect(jsonPath("$.address").value("Building A"))
            .andExpect(jsonPath("$.department.idDepartment").value(2));
    }

    @Test
    void createsStudentWithoutDepartment() throws Exception {
        mvc.perform(post("/students/createStudent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"firstName": "Test"}
                    """))
            .andExpect(status().isOk());

        ArgumentCaptor<Student> submitted = ArgumentCaptor.forClass(Student.class);
        verify(studentService).saveStudent(submitted.capture());
        assertThat(submitted.getValue().getDepartment()).isNull();
        verifyNoInteractions(departmentRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{\"idDepartment\": 2}"})
    void updatesExistingStudentWithOptionalDepartment(String departmentJson) throws Exception {
        Student existing = new Student();
        existing.setIdStudent(1L);
        existing.setFirstName("Before");
        Department department = new Department();
        department.setIdDepartment(2L);
        when(departmentRepository.findById(2L)).thenReturn(Optional.of(department));
        when(studentService.getStudentById(1L)).thenReturn(existing);
        when(studentService.saveStudent(existing)).thenReturn(existing);

        mvc.perform(put("/students/updateStudent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"idStudent": 1, "firstName": "After", "department": %s}
                    """.formatted(departmentJson)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.idStudent").value(1))
            .andExpect(jsonPath("$.firstName").value("After"));

        verify(studentService).saveStudent(existing);
        assertThat(existing.getDepartment()).isSameAs("null".equals(departmentJson) ? null : department);
    }

    @Test
    void rejectsUpdateWithoutStudentId() throws Exception {
        mvc.perform(put("/students/updateStudent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(studentService, departmentRepository);
    }

    @Test
    void rejectsUpdateForUnknownStudent() throws Exception {
        mvc.perform(put("/students/updateStudent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"idStudent": 99}
                    """))
            .andExpect(status().isNotFound());

        verify(studentService).getStudentById(99L);
        verify(studentService, never()).saveStudent(any());
        verifyNoInteractions(departmentRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"idDepartment\": 99}"})
    void rejectsCreateWithInvalidDepartmentReference(String departmentJson) throws Exception {
        mvc.perform(post("/students/createStudent")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"department": %s}
                    """.formatted(departmentJson)))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(studentService);
    }
}
