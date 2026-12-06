package tn.esprit.studentmanagement.controllers;

import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tn.esprit.studentmanagement.DTO.CreateEnrollmentRequest;
import tn.esprit.studentmanagement.DTO.UpdateEnrollmentRequest;
import tn.esprit.studentmanagement.entities.Course;
import tn.esprit.studentmanagement.entities.Enrollment;
import tn.esprit.studentmanagement.entities.Student;
import tn.esprit.studentmanagement.repositories.CourseRepository;
import tn.esprit.studentmanagement.repositories.StudentRepository;
import tn.esprit.studentmanagement.services.IEnrollment;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/Enrollment")
@CrossOrigin(origins = "http://localhost:4200")
@AllArgsConstructor
public class EnrollmentController {
    private final IEnrollment enrollmentService;
    private final StudentRepository studentRepository;
    private final CourseRepository courseRepository;

    @GetMapping("/getAllEnrollment")
    public List<Enrollment> getAllEnrollment() { return enrollmentService.getAllEnrollments(); }

    @GetMapping("/getEnrollment/{id}")
    public Enrollment getEnrollment(@PathVariable Long id) { return enrollmentService.getEnrollmentById(id); }

    @PostMapping("/createEnrollment")
    public Enrollment createEnrollment(@RequestBody CreateEnrollmentRequest request) {
        Enrollment enrollment = new Enrollment();

        enrollment.setEnrollmentDate(request.enrollmentDate());
        enrollment.setGrade(request.grade());
        enrollment.setStatus(request.status());
        enrollment.setStudent(request.student() == null ? null : findStudent(request.student().idStudent()));
        enrollment.setCourse(request.course() == null ? null : findCourse(request.course().idCourse()));

        return enrollmentService.saveEnrollment(enrollment);
    }

    @PutMapping("/updateEnrollment")
    public Enrollment updateEnrollment(@RequestBody UpdateEnrollmentRequest request) {
        if (request.idEnrollment() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "idEnrollment is required");
        }

        Enrollment enrollment;
        try {
            enrollment = enrollmentService.getEnrollmentById(request.idEnrollment());
        } catch (NoSuchElementException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Enrollment not found", e);
        }

        enrollment.setEnrollmentDate(request.enrollmentDate());
        enrollment.setGrade(request.grade());
        enrollment.setStatus(request.status());
        enrollment.setStudent(request.student() == null ? null : findStudent(request.student().idStudent()));
        enrollment.setCourse(request.course() == null ? null : findCourse(request.course().idCourse()));

        return enrollmentService.saveEnrollment(enrollment);
    }

    private Student findStudent(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "idStudent is required when student is supplied");
        }
        return studentRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student not found"));
    }

    private Course findCourse(Long id) {
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "idCourse is required when course is supplied");
        }
        return courseRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Course not found"));
    }

    @DeleteMapping("/deleteEnrollment/{id}")
    public void deleteEnrollment(@PathVariable Long id) {
        enrollmentService.deleteEnrollment(id); }
}
