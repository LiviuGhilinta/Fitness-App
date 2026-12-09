package ro.aifitness.coach.dto;
public record AuthResponse(String accessToken,String tokenType,String email,String displayName) {}