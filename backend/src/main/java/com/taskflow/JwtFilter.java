package com.taskflow;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;
@Component public class JwtFilter extends OncePerRequestFilter {
 private final JwtService jwt; private final UserRepo users;
 public JwtFilter(JwtService jwt,UserRepo users){this.jwt=jwt;this.users=users;}
 @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
  String header=req.getHeader("Authorization");
  if(header!=null && header.startsWith("Bearer ")) {
   try {String email=jwt.getEmail(header.substring(7)); users.findByEmail(email).ifPresent(user -> {
    var auth=new UsernamePasswordAuthenticationToken(user.email,null,List.of(new SimpleGrantedAuthority("ROLE_"+user.role.name())));
    SecurityContextHolder.getContext().setAuthentication(auth);
   });} catch(io.jsonwebtoken.JwtException | IllegalArgumentException ignored) {SecurityContextHolder.clearContext();}
  }
  chain.doFilter(req,res);
 }
}
