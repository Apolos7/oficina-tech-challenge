package br.com.fiap.oficina.adapter.in.security;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

public final class TokenIssuer {
    private final JwtEncoder encoder;
    private final long validitySeconds;

    public TokenIssuer(@Value("${security.jwt.secret}") String encodedSecret,
                       @Value("${security.jwt.validity-seconds:900}") long validitySeconds) {
        byte[] keyBytes = Base64.getDecoder().decode(encodedSecret);
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("A chave JWT deve ter pelo menos 256 bits");
        }
        SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        if (validitySeconds <= 0) throw new IllegalArgumentException("Validade do JWT deve ser positiva");
        this.validitySeconds = validitySeconds;
    }

    public DadosToken emitir(Authentication autenticacao) {
        Instant agora = Instant.now();
        List<String> papeis = autenticacao.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_")).map(authority -> authority.substring(5)).sorted().toList();
        List<String> scopes = autenticacao.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(authority -> !authority.startsWith("ROLE_")).sorted().toList();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("oficina")
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(validitySeconds))
                .subject(autenticacao.getName())
                .claim("roles", papeis)
                .claim("scope", String.join(" ", scopes))
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new DadosToken(token, "Bearer", validitySeconds, papeis, scopes);
    }

    public record DadosToken(String accessToken, String tokenType, long expiresIn,
                             List<String> roles, List<String> scopes) { }
}
