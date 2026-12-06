package tn.esprit.studentmanagement.DTO;

import tn.esprit.studentmanagement.entities.Status;

import tn.esprit.studentmanagement.DTO.CreateEnrollmentRequest.StudentReference;
import tn.esprit.studentmanagement.DTO.CreateEnrollmentRequest.CourseReference;

import java.time.LocalDate;

public record UpdateEnrollmentRequest(
    Long idEnrollment,
    LocalDate enrollmentDate,
    Double grade,
    Status status,
    StudentReference student,
    CourseReference course
) {}
