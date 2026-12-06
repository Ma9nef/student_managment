package tn.esprit.studentmanagement.DTO;

import tn.esprit.studentmanagement.entities.Status;

import java.time.LocalDate;

public record CreateEnrollmentRequest(
    LocalDate enrollmentDate,
    Double grade,
    Status status,
    StudentReference student,
    CourseReference course
) {
    public record StudentReference(Long idStudent) {}
    public record CourseReference(Long idCourse) {}
}
