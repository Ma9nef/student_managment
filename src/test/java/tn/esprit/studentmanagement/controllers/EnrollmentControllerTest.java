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
import tn.esprit.studentmanagement.entities.Course;
import tn.esprit.studentmanagement.entities.Enrollment;
import tn.esprit.studentmanagement.entities.Student;
import tn.esprit.studentmanagement.repositories.CourseRepository;
import tn.esprit.studentmanagement.repositories.StudentRepository;
import tn.esprit.studentmanagement.services.IEnrollment;

import java.util.NoSuchElementException;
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

@WebMvcTest(EnrollmentController.class)
class EnrollmentControllerTest {
    @Autowired
    private MockMvc mvc;

    @MockBean
    private IEnrollment enrollmentService;

    @MockBean
    private StudentRepository studentRepository;

    @MockBean
    private CourseRepository courseRepository;

    @Test
    void createsEnrollmentWithExistingStudentAndCourse() throws Exception {
        Student student = new Student();
        student.setIdStudent(2L);
        Course course = new Course();
        course.setIdCourse(3L);
        when(studentRepository.findById(2L)).thenReturn(Optional.of(student));
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        when(enrollmentService.saveEnrollment(any(Enrollment.class))).thenAnswer(invocation -> {
            Enrollment enrollment = invocation.getArgument(0);
            assertThat(enrollment.getIdEnrollment()).isNull();
            assertThat(enrollment.getStudent()).isSameAs(student);
            assertThat(enrollment.getCourse()).isSameAs(course);
            enrollment.setIdEnrollment(1L);
            return enrollment;
        });

        mvc.perform(post("/Enrollment/createEnrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "idEnrollment": 99,
                      "enrollmentDate": "2026-12-01",
                      "grade": 15.5,
                      "status": "ACTIVE",
                      "student": {"idStudent": 2},
                      "course": {"idCourse": 3}
                    }
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.idEnrollment").value(1))
            .andExpect(jsonPath("$.enrollmentDate").value("2026-12-01"))
            .andExpect(jsonPath("$.grade").value(15.5))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.student.idStudent").value(2))
            .andExpect(jsonPath("$.course.idCourse").value(3));
    }

    @Test
    void createsEnrollmentWithoutRelationships() throws Exception {
        mvc.perform(post("/Enrollment/createEnrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"status": "ACTIVE"}
                    """))
            .andExpect(status().isOk());

        ArgumentCaptor<Enrollment> submitted = ArgumentCaptor.forClass(Enrollment.class);
        verify(enrollmentService).saveEnrollment(submitted.capture());
        assertThat(submitted.getValue().getStudent()).isNull();
        assertThat(submitted.getValue().getCourse()).isNull();
        verifyNoInteractions(studentRepository, courseRepository);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void updatesExistingEnrollmentWithOptionalRelationships(boolean includeRelationships) throws Exception {
        Enrollment existing = new Enrollment();
        existing.setIdEnrollment(1L);
        existing.setGrade(10.0);
        Student student = new Student();
        student.setIdStudent(2L);
        Course course = new Course();
        course.setIdCourse(3L);
        when(studentRepository.findById(2L)).thenReturn(Optional.of(student));
        when(courseRepository.findById(3L)).thenReturn(Optional.of(course));
        when(enrollmentService.getEnrollmentById(1L)).thenReturn(existing);
        when(enrollmentService.saveEnrollment(existing)).thenReturn(existing);

        String studentJson = includeRelationships ? "{\"idStudent\": 2}" : "null";
        String courseJson = includeRelationships ? "{\"idCourse\": 3}" : "null";
        mvc.perform(put("/Enrollment/updateEnrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "idEnrollment": 1,
                      "enrollmentDate": "2026-12-02",
                      "grade": 18.0,
                      "status": "COMPLETED",
                      "student": %s,
                      "course": %s
                    }
                    """.formatted(studentJson, courseJson)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.idEnrollment").value(1))
            .andExpect(jsonPath("$.enrollmentDate").value("2026-12-02"))
            .andExpect(jsonPath("$.grade").value(18.0))
            .andExpect(jsonPath("$.status").value("COMPLETED"));

        verify(enrollmentService).saveEnrollment(existing);
        assertThat(existing.getStudent()).isSameAs(includeRelationships ? student : null);
        assertThat(existing.getCourse()).isSameAs(includeRelationships ? course : null);
    }

    @Test
    void rejectsUpdateWithoutEnrollmentId() throws Exception {
        mvc.perform(put("/Enrollment/updateEnrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(enrollmentService, studentRepository, courseRepository);
    }

    @Test
    void rejectsUpdateForUnknownEnrollment() throws Exception {
        when(enrollmentService.getEnrollmentById(99L)).thenThrow(new NoSuchElementException());

        mvc.perform(put("/Enrollment/updateEnrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"idEnrollment": 99}
                    """))
            .andExpect(status().isNotFound());

        verify(enrollmentService).getEnrollmentById(99L);
        verify(enrollmentService, never()).saveEnrollment(any());
        verifyNoInteractions(studentRepository, courseRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"student\": {}}",
        "{\"student\": {\"idStudent\": 99}}",
        "{\"course\": {}}",
        "{\"course\": {\"idCourse\": 99}}"
    })
    void rejectsCreateWithInvalidRelationship(String requestBody) throws Exception {
        mvc.perform(post("/Enrollment/createEnrollment")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
            .andExpect(status().isBadRequest());

        verifyNoInteractions(enrollmentService);
    }
}
