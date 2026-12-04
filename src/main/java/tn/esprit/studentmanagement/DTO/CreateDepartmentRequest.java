package tn.esprit.studentmanagement.DTO;

public record CreateDepartmentRequest(
    String name,
    String location,
    String phone,
    String head
) {}
