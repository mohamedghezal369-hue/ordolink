package tn.ordolink.gateway;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class JwtAuthorizationFilter implements GlobalFilter, Ordered {
    private final SecretKey jwtKey;
    public JwtAuthorizationFilter(@Value("${ordolink.jwt-secret}") String secret) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT_SECRET must contain at least 32 bytes");
        this.jwtKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        if (request.getMethod() == HttpMethod.OPTIONS || path.startsWith("/api/v1/auth/")) return chain.filter(exchange);
        String authorization = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.startsWith("Bearer ")) return reject(exchange, HttpStatus.UNAUTHORIZED, "Bearer token required");
        Claims claims;
        try { claims = Jwts.parser().verifyWith(jwtKey).build().parseSignedClaims(authorization.substring(7)).getPayload(); }
        catch (RuntimeException ex) { return reject(exchange, HttpStatus.UNAUTHORIZED, "Invalid or expired token"); }
        String userId = claims.getSubject();
        String role = claims.get("role", String.class);
        if (!isUuid(userId) || !SetOfRoles.VALUES.contains(role)) return reject(exchange, HttpStatus.UNAUTHORIZED, "Invalid token claims");
        if (!authorized(request, path, userId, role)) return reject(exchange, HttpStatus.FORBIDDEN, "Role or resource access denied");
        ServerHttpRequest forwarded = request.mutate().headers(headers -> {
            headers.remove("X-User-Id");
            headers.remove("X-User-Role");
            headers.set("X-User-Id", userId);
            headers.set("X-User-Role", role);
        }).build();
        return chain.filter(exchange.mutate().request(forwarded).build());
    }

    private static boolean authorized(ServerHttpRequest request, String path, String userId, String role) {
        HttpMethod method = request.getMethod();
        if (path.equals("/api/v1/notifications") && method == HttpMethod.GET) return role.equals("PHARMACIEN");
        if (path.equals("/api/v1/ordonnances") && method == HttpMethod.POST) return role.equals("MEDECIN");
        if (path.equals("/api/v1/ordonnances") && method == HttpMethod.GET) {
            return role.equals("PATIENT") && userId.equals(request.getQueryParams().getFirst("patientId"));
        }
        if (path.startsWith("/api/v1/ordonnances/") && method == HttpMethod.GET && !path.equals("/api/v1/ordonnances/search")) {
            return role.equals("PATIENT") || role.equals("MEDECIN") || role.equals("PHARMACIEN");
        }
        if (path.startsWith("/api/v1/ordonnances/") && path.endsWith("/deliver") && method == HttpMethod.POST) return role.equals("PHARMACIEN");
        if (path.equals("/api/v1/delivrances") && method == HttpMethod.POST) return role.equals("PHARMACIEN");
        if (path.equals("/api/v1/delivrances") && method == HttpMethod.GET) {
            if (request.getQueryParams().containsKey("patientId")) {
                return role.equals("PATIENT") && userId.equals(request.getQueryParams().getFirst("patientId"));
            }
            return role.equals("PHARMACIEN") || role.equals("MEDECIN");
        }
        if (path.startsWith("/api/v1/delivrances/") && method == HttpMethod.GET) return role.equals("PHARMACIEN") || role.equals("MEDECIN");
        if (path.startsWith("/api/v1/medicaments/") || path.equals("/api/v1/medicaments")) {
            if (method == HttpMethod.GET) return true;
            return isWrite(method) && role.equals("PHARMACIEN");
        }
        if (path.startsWith("/api/v1/stock/") && isWrite(method)) return role.equals("PHARMACIEN");
        if (path.startsWith("/api/v1/stock/") && method == HttpMethod.GET) return true;
        if (path.startsWith("/api/v1/patients/") && method == HttpMethod.GET && role.equals("PATIENT")) {
            return path.substring("/api/v1/patients/".length()).equals(userId);
        }
        if (path.equals("/api/v1/patients/lookup") && method == HttpMethod.GET) return role.equals("MEDECIN");
        if (path.equals("/api/v1/patients/search") && method == HttpMethod.GET) return role.equals("MEDECIN");
        if (path.equals("/api/v1/ordonnances/search") && method == HttpMethod.GET) return role.equals("MEDECIN") || role.equals("PHARMACIEN");
        return false;
    }
    private static boolean isWrite(HttpMethod method) { return method == HttpMethod.POST || method == HttpMethod.PUT || method == HttpMethod.PATCH || method == HttpMethod.DELETE; }
    private static boolean isUuid(String value) { try { UUID.fromString(value); return true; } catch (RuntimeException ex) { return false; } }
    private static Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, String message) {
        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = ("{\"error\":\"" + message + "\"}").getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }
    @Override public int getOrder() { return -100; }
    private static final class SetOfRoles { static final java.util.Set<String> VALUES = java.util.Set.of("MEDECIN", "PHARMACIEN", "PATIENT"); }
}
