package ro.aifitness.coach.service.impl;
import ro.aifitness.coach.dto.*;import ro.aifitness.coach.entity.UserEntity;import ro.aifitness.coach.repository.UserRepository;import ro.aifitness.coach.service.*;import org.springframework.security.authentication.*;import org.springframework.security.crypto.password.PasswordEncoder;import org.springframework.stereotype.Service;import java.util.Locale;
@Service public class AuthServiceImpl implements AuthService{
 private final UserRepository users;private final PasswordEncoder passwords;private final AuthenticationManager auth;private final JwtTokenService tokens;
 public AuthServiceImpl(UserRepository u,PasswordEncoder p,AuthenticationManager a,JwtTokenService t){users=u;passwords=p;auth=a;tokens=t;}
 public AuthResponse register(RegisterRequest r){String email=r.email().trim().toLowerCase(Locale.ROOT);if(users.existsByEmailIgnoreCase(email))throw new IllegalArgumentException("Email already registered.");UserEntity u=users.save(new UserEntity(email,r.displayName().trim(),passwords.encode(r.password()),"LOCAL"));return response(u);}
 public AuthResponse login(LoginRequest r){String email=r.email().trim().toLowerCase(Locale.ROOT);auth.authenticate(new UsernamePasswordAuthenticationToken(email,r.password()));return response(users.findByEmailIgnoreCase(email).orElseThrow());}
 public AuthResponse loginOAuth(String email,String name,String provider){String normalized=email.toLowerCase(Locale.ROOT);UserEntity u=users.findByEmailIgnoreCase(normalized).orElseGet(()->users.save(new UserEntity(normalized,name,null,provider)));return response(u);}
 private AuthResponse response(UserEntity u){return new AuthResponse(tokens.issue(u.getEmail(),u.getDisplayName()),"Bearer",u.getEmail(),u.getDisplayName());}
}