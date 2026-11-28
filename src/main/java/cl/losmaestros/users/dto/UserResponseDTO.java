package cl.losmaestros.users.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserResponseDTO {
    private String rut;
    private String name;
    private String position;
    private String email;
    private String phone;
    private String status;
}