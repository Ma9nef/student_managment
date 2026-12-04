package tn.esprit.studentmanagement.controllers;

import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.studentmanagement.DTO.CreateDepartmentRequest;
import tn.esprit.studentmanagement.DTO.UpdateDepartmentRequest;
import tn.esprit.studentmanagement.entities.Department;
import tn.esprit.studentmanagement.services.IDepartmentService;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/Department")
@CrossOrigin(origins = "http://localhost:4200")
@AllArgsConstructor
public class DepartmentController {
    private IDepartmentService departmentService;

    @GetMapping("/getAllDepartment")
    public List<Department> getAllDepartment() { return departmentService.getAllDepartments(); }

    @GetMapping("/getDepartment/{id}")
    public Department getDepartment(@PathVariable Long id) { return departmentService.getDepartmentById(id); }

    @PostMapping("/createDepartment")
    public Department createDepartment(@RequestBody CreateDepartmentRequest request) {
        Department department = new Department();
        department.setName(request.name());
        department.setLocation(request.location());
        department.setPhone(request.phone());
        department.setHead(request.head());

        return departmentService.saveDepartment(department);
    }

    @PutMapping("/updateDepartment")
    public Department updateDepartment(@RequestBody UpdateDepartmentRequest request) {
        if (request.idDepartment() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "idDepartment is required");
        }

        Department department;
        try {
            department = departmentService.getDepartmentById(request.idDepartment());
        } catch (NoSuchElementException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found", e);
        }

        department.setName(request.name());
        department.setLocation(request.location());
        department.setPhone(request.phone());
        department.setHead(request.head());

        return departmentService.saveDepartment(department);
    }

    @DeleteMapping("/deleteDepartment/{id}")
    public void deleteDepartment(@PathVariable Long id) {
      departmentService.deleteDepartment(id); }
}
