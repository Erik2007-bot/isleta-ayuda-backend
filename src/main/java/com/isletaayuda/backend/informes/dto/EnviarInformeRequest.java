package com.isletaayuda.backend.informes.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EnviarInformeRequest(
        @NotBlank @Email @Size(max = 254)
        @Pattern(regexp = "[^\\s,;<>@]+@[^\\s,;<>@]+\\.[^\\s,;<>@]+") String email) {}
