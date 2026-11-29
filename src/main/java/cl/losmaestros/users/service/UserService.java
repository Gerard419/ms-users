package cl.losmaestros.users.service;

import cl.losmaestros.users.dto.UserRequestDTO;
import cl.losmaestros.users.dto.UserResponseDTO;
import cl.losmaestros.users.exception.UserAlreadyExistsException;
import cl.losmaestros.users.exception.UserNotFoundException;
import cl.losmaestros.users.service.Auth0ManagementService.Auth0User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final SecureRandom RNG = new SecureRandom();
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "!@#$%^&*-_";
    private static final String ALL_CHARS = UPPER + LOWER + DIGITS + SPECIAL;
    private static final int TEMP_PASSWORD_LENGTH = 24;

    private final Auth0ManagementService auth0Service;

    // Contraseña temporal que cumple la política de Auth0, incluye los 4 tipos
    // de caracteres y nunca repite el mismo carácter 3 veces seguidas -.-
    private static String generateTempPassword() {
        StringBuilder sb = new StringBuilder(TEMP_PASSWORD_LENGTH);
        for (String set : new String[]{UPPER, LOWER, DIGITS, SPECIAL}) {
            sb.append(set.charAt(RNG.nextInt(set.length())));
        }
        while (sb.length() < TEMP_PASSWORD_LENGTH) {
            char c = ALL_CHARS.charAt(RNG.nextInt(ALL_CHARS.length()));
            int n = sb.length();
            if (n >= 2 && sb.charAt(n - 1) == c && sb.charAt(n - 2) == c) continue;
            sb.append(c);
        }
        return sb.toString();
    }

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
        String tempPassword = generateTempPassword();
        Auth0User created = auth0Service.createUser(dto, tempPassword);
        auth0Service.sendPasswordSetupEmail(dto.getEmail());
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
                .position(String.valueOf(meta.getOrDefault("position", "Cliente")))
                .email(auth0User.email() != null ? auth0User.email() : "")
                .phone(String.valueOf(meta.getOrDefault("phone", "")))
                .status(blocked ? "Inactivo" : String.valueOf(meta.getOrDefault("status", "Activo")))
                .build();
    }
}