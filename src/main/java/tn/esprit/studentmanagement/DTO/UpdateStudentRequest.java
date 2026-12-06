package tn.esprit.studentmanagement.DTO;

import tn.esprit.studentmanagement.DTO.CreateStudentRequest.DepartmentReference;

import java.time.LocalDate;

public record UpdateStudentRequest(
    Long idStudent,
    String firstName,
    String lastName,
    String email,
    String phone,
    LocalDate dateOfBirth,
    String address,
    DepartmentReference department
) {}
