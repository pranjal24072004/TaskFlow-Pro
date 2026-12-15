package com.taskflow;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import org.springframework.dao.DataIntegrityViolationException;
@RestController @RequestMapping("/api/auth") public class AuthController {
 private final UserRepo repo;private final PasswordEncoder encoder;private final JwtService jwt;
 public AuthController(UserRepo repo,PasswordEncoder encoder,JwtService jwt){this.repo=repo;this.encoder=encoder;this.jwt=jwt;}
 public record Register(@NotBlank @Size(max=255) String fullName,@NotBlank @Email @Size(max=255) String email,@NotBlank @Size(min=8,max=72) String password){}
 public record Login(@NotBlank @Size(max=255) String email,@NotBlank @Size(max=72) String password){}
 @PostMapping("/register") public ResponseEntity<?> register(@Valid @RequestBody Register request){
  if(request.password().getBytes(StandardCharsets.UTF_8).length>72) return ResponseEntity.badRequest().body(Map.of("error","Password exceeds 72 UTF-8 bytes"));
  String email=request.email().trim().toLowerCase(Locale.ROOT);if(repo.existsByEmail(email)) return ResponseEntity.status(409).body(Map.of("error","Email already registered"));
  User u=new User();u.fullName=request.fullName().trim();u.email=email;u.passwordHash=encoder.encode(request.password());u.role=User.Role.EMPLOYEE;
  try { repo.save(u); } catch(DataIntegrityViolationException ex) { return ResponseEntity.status(409).body(Map.of("error","Email already registered")); }
  return ResponseEntity.status(201).body(Map.of("accessToken",jwt.create(u),"name",u.fullName,"user",UserView.from(u)));
 }
 @PostMapping("/login") public ResponseEntity<?> login(@Valid @RequestBody Login request){
  if(request.password().getBytes(StandardCharsets.UTF_8).length>72) return ResponseEntity.status(401).body(Map.of("error","Invalid credentials"));
  var user=repo.findByEmail(request.email().trim().toLowerCase(Locale.ROOT));
  if(user.isEmpty() || !encoder.matches(request.password(),user.get().passwordHash)) return ResponseEntity.status(401).body(Map.of("error","Invalid credentials"));
  return ResponseEntity.ok(Map.of("accessToken",jwt.create(user.get()),"name",user.get().fullName,"user",UserView.from(user.get())));
 }
 @GetMapping("/me") public UserView me(Authentication auth){return UserView.from(repo.findByEmail(auth.getName()).orElseThrow());}
}
