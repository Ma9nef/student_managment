package tn.esprit.studentmanagement.DTO;

public record UpdateDepartmentRequest(
    Long idDepartment,
    String name,
    String location,
    String phone,
    String head
) {}
