package cl.losmaestros.users.controller;

import cl.losmaestros.users.dto.UserRequestDTO;
import cl.losmaestros.users.dto.UserResponseDTO;
import cl.losmaestros.users.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    // --- Endpoints de Administración (/api/admin/employees -> /admin/employees) ---

    @GetMapping("/admin/employees")
    public ResponseEntity<List<UserResponseDTO>> getUsers() {
        return ResponseEntity.ok(userService.getAll());
    }

    @GetMapping("/admin/employees/{rut}")
    public ResponseEntity<UserResponseDTO> getUserByRut(@PathVariable String rut) {
        return ResponseEntity.ok(userService.getByRut(rut));
    }

    @PostMapping("/admin/employees")
    public ResponseEntity<UserResponseDTO> createUser(@Valid @RequestBody UserRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.save(dto));
    }

    @PutMapping("/admin/employees/{rut}")
    public ResponseEntity<UserResponseDTO> updateUser(
            @PathVariable String rut,
            @Valid @RequestBody UserRequestDTO dto
    ) {
        return ResponseEntity.ok(userService.update(rut, dto));
    }

    @DeleteMapping("/admin/employees/{rut}")
    public ResponseEntity<Void> deleteUser(@PathVariable String rut) {
        userService.deleteByRut(rut);
        return ResponseEntity.noContent().build();
    }
}