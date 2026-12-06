package tn.esprit.studentmanagement.DTO;

import java.time.LocalDate;

public record CreateStudentRequest(
    String firstName,
    String lastName,
    String email,
    String phone,
    LocalDate dateOfBirth,
    String address,
    DepartmentReference department
) {
    public record DepartmentReference(Long idDepartment) {}
}
