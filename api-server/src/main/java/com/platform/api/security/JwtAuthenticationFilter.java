package com.platform.api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Runs once per request, before Spring Security's authorization checks.
 * Deliberately does the minimum: extract token, validate signature/expiry,
 * load the user, populate the SecurityContext. It does NOT decide whether
 * the endpoint requires auth at all — that's SecurityConfig's job via
 * requestMatchers. Keeping these concerns separate means this filter's
 * logic never needs to know which paths are public.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (!StringUtils.hasText(header) || !header.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        String token = header.substring(7);

        try {
            if (jwtService.isValid(token) && !jwtService.isExpired(token)
                    && SecurityContextHolder.getContext().getAuthentication() == null) {

                // Email is embedded as a claim at issuance time specifically so
                // this filter can resolve the user without a lookup-by-id path
                // in UserDetailsService (Spring Security's contract is
                // username-based, and email IS our username).
                String email = jwtService.extractEmail(token);
                UserDetails userDetails = userDetailsService.loadUserByUsername(email);

                var authToken = new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities());
                authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authToken);
            }
        } catch (Exception ex) {
            // Any malformed/tampered token results in an unauthenticated request,
            // not a 500 — let the request continue and Spring Security's
            // authorization layer reject it with a proper 401/403.
            SecurityContextHolder.clearContext();
        }

        chain.doFilter(request, response);
    }
}
