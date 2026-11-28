package cl.losmaestros.users.service;

import cl.losmaestros.users.dto.UserRequestDTO;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class Auth0ManagementService {

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;
    private final String audience;
    private final String spaClientId;
    private final Map<String, String> roleMap;

    private static final String DB_CONNECTION = "Username-Password-Authentication";

    private String cachedToken;
    private Instant tokenExpiry = Instant.EPOCH;

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TokenResponse(String access_token, Integer expires_in) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Auth0Role(String id, String name) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Auth0User(
            String user_id,
            String email,
            String name,
            Boolean blocked,
            Map<String, Object> user_metadata
    ) {}

    public Auth0ManagementService(
            @Value("${auth0.domain}") String domain,
            @Value("${auth0.management.client-id}") String clientId,
            @Value("${auth0.management.client-secret}") String clientSecret,
            @Value("${auth0.management.audience}") String audience,
            @Value("${auth0.roles.admin}") String adminRoleId,
            @Value("${auth0.roles.cliente}") String clienteRoleId,
            @Value("${auth0.spa-client-id:}") String spaClientId
    ) {
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.audience = audience;
        this.spaClientId = spaClientId;
        this.restClient = RestClient.builder()
                .baseUrl("https://" + domain)
                .build();
        this.roleMap = Map.of(
                "ADMIN", adminRoleId,
                "CLIENTE", clienteRoleId
        );
    }

    private synchronized String getManagementToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiry)) {
            return cachedToken;
        }
        TokenResponse response = restClient.post()
                .uri("/oauth/token")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "client_id", clientId,
                        "client_secret", clientSecret,
                        "audience", audience,
                        "grant_type", "client_credentials"
                ))
                .retrieve()
                .body(TokenResponse.class);

        this.cachedToken = response.access_token();
        int expiresIn = response.expires_in() != null ? response.expires_in() : 86400;
        this.tokenExpiry = Instant.now().plusSeconds(expiresIn - 60L);
        return this.cachedToken;
    }

    // GET /api/v2/users
    public List<Auth0User> getAllUsers() {
        Auth0User[] users = restClient.get()
                .uri("/api/v2/users")
                .header("Authorization", "Bearer " + getManagementToken())
                .retrieve()
                .body(Auth0User[].class);
        return users != null ? Arrays.asList(users) : List.of();
    }

    // POST /api/v2/users
    public Auth0User createUser(UserRequestDTO dto, String tempPassword) {
        Map<String, Object> body = new HashMap<>();
        body.put("connection", DB_CONNECTION);
        body.put("email", dto.getEmail());
        body.put("name", dto.getName());
        body.put("password", tempPassword);
        body.put("blocked", "Inactivo".equalsIgnoreCase(dto.getStatus()));
        body.put("user_metadata", buildUserMetadata(dto));

        Auth0User created = restClient.post()
                .uri("/api/v2/users")
                .header("Authorization", "Bearer " + getManagementToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(Auth0User.class);

        if (created != null && created.user_id() != null) {
            syncUserRole(created.user_id(), dto.getPosition());
        }
        return created;
    }

    // POST /dbconnections/change_password
    // Auth0 envía al usuario el correo "Change Password" para que defina su contraseña!
    // este es un endpoint público: se usa el client_id de la SPA, no el token de Management!
    public void sendPasswordSetupEmail(String email) {
        if (spaClientId == null || spaClientId.isBlank()) {
            throw new IllegalStateException("auth0.spa-client-id (AUTH0_SPA_CLIENT_ID) no está configurado.");
        }
        restClient.post()
                .uri("/dbconnections/change_password")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "client_id", spaClientId,
                        "email", email,
                        "connection", DB_CONNECTION
                ))
                .retrieve()
                .toBodilessEntity();
    }

    // PATCH /api/v2/users/{user_id}
    public void updateUser(String auth0UserId, UserRequestDTO dto) {
        Map<String, Object> body = Map.of(
                "name", dto.getName(),
                "email", dto.getEmail(),
                "blocked", "Inactivo".equalsIgnoreCase(dto.getStatus()),
                "user_metadata", buildUserMetadata(dto)
        );

        restClient.patch()
                .uri("/api/v2/users/{id}", auth0UserId)
                .header("Authorization", "Bearer " + getManagementToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();

        syncUserRole(auth0UserId, dto.getPosition());
    }

    // DELETE /api/v2/users/{user_id}
    public void deleteUser(String auth0UserId) {
        restClient.delete()
                .uri("/api/v2/users/{id}", auth0UserId)
                .header("Authorization", "Bearer " + getManagementToken())
                .retrieve()
                .toBodilessEntity();
    }

    // GET, DELETE y POST /api/v2/users/{user_id}/roles
    public void syncUserRole(String auth0UserId, String position) {
        String key = position.toUpperCase().contains("ADMIN") ? "ADMIN" : "CLIENTE";
        String targetRoleId = roleMap.get(key);
        if (targetRoleId == null || targetRoleId.isBlank()) return;

        String token = getManagementToken();

        // 1. Obtener roles actuales del usuario
        Auth0Role[] currentRoles = restClient.get()
                .uri("/api/v2/users/{id}/roles", auth0UserId)
                .header("Authorization", "Bearer " + token)
                .retrieve()
                .body(Auth0Role[].class);

        // 2. Eliminar roles anteriores si existen
        if (currentRoles != null && currentRoles.length > 0) {
            List<String> oldRoleIds = Arrays.stream(currentRoles)
                    .map(Auth0Role::id)
                    .toList();

            restClient.method(HttpMethod.DELETE)
                    .uri("/api/v2/users/{id}/roles", auth0UserId)
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("roles", oldRoleIds))
                    .retrieve()
                    .toBodilessEntity();
        }

        // 3. Asignar el nuevo rol correspondiente al cargo
        restClient.post()
                .uri("/api/v2/users/{id}/roles", auth0UserId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("roles", List.of(targetRoleId)))
                .retrieve()
                .toBodilessEntity();
    }

    private Map<String, Object> buildUserMetadata(UserRequestDTO dto) {
        return Map.of(
                "rut", dto.getRut(),
                "position", dto.getPosition(),
                "phone", dto.getPhone(),
                "status", dto.getStatus()
        );
    }
}