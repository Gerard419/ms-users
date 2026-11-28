package cl.losmaestros.users.service;

import cl.losmaestros.users.dto.UserRequestDTO;
import cl.losmaestros.users.dto.UserResponseDTO;
import cl.losmaestros.users.exception.UserAlreadyExistsException;
import cl.losmaestros.users.exception.UserNotFoundException;
import cl.losmaestros.users.service.Auth0ManagementService.Auth0User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final Auth0ManagementService auth0Service;

    public List<UserResponseDTO> getAll() {
        return auth0Service.getAllUsers().stream()
                .filter(u -> extractMetadata(u).containsKey("rut"))
                .map(this::mapToDTO)
                .toList();
    }

    public UserResponseDTO getByRut(String rut) {
        return mapToDTO(findAuth0UserByRut(rut));
    }

    public UserResponseDTO save(UserRequestDTO dto) {
        boolean exists = getAll().stream()
                .anyMatch(e -> e.getRut().equalsIgnoreCase(dto.getRut()));
        if (exists) {
            throw new UserAlreadyExistsException("El RUT " + dto.getRut() + " ya está registrado.");
        }
        String tempPassword = "Tmp#" + UUID.randomUUID().toString().substring(0, 8) + "A1";
        Auth0User created = auth0Service.createUser(dto, tempPassword);
        return mapToDTO(created);
    }

    public UserResponseDTO update(String rut, UserRequestDTO dto) {
        Auth0User auth0User = findAuth0UserByRut(rut);
        dto.setRut(rut);
        auth0Service.updateUser(auth0User.user_id(), dto);

        return UserResponseDTO.builder()
                .rut(dto.getRut())
                .name(dto.getName())
                .position(dto.getPosition())
                .email(dto.getEmail())
                .phone(dto.getPhone())
                .status(dto.getStatus())
                .build();
    }

    public void deleteByRut(String rut) {
        Auth0User auth0User = findAuth0UserByRut(rut);
        auth0Service.deleteUser(auth0User.user_id());
    }

    private Auth0User findAuth0UserByRut(String rut) {
        return auth0Service.getAllUsers().stream()
                .filter(u -> rut.equalsIgnoreCase(String.valueOf(extractMetadata(u).get("rut"))))
                .findFirst()
                .orElseThrow(() -> new UserNotFoundException("Usuario con RUT " + rut + " no encontrado"));
    }

    private Map<String, Object> extractMetadata(Auth0User auth0User) {
        return auth0User.user_metadata() != null ? auth0User.user_metadata() : Map.of();
    }

    public UserResponseDTO mapToDTO(Auth0User auth0User) {
        Map<String, Object> meta = extractMetadata(auth0User);
        boolean blocked = Boolean.TRUE.equals(auth0User.blocked());

        return UserResponseDTO.builder()
                .rut(String.valueOf(meta.getOrDefault("rut", "")))
                .name(auth0User.name() != null ? auth0User.name() : "")
                .position(String.valueOf(meta.getOrDefault("position", "Vendedor")))
                .email(auth0User.email() != null ? auth0User.email() : "")
                .phone(String.valueOf(meta.getOrDefault("phone", "")))
                .status(blocked ? "Inactivo" : String.valueOf(meta.getOrDefault("status", "Activo")))
                .build();
    }
}