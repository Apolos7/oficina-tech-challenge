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

public final class EmissorDeToken {
    private final JwtEncoder codificadorJwt;
    private final long validadeEmSegundos;

    public EmissorDeToken(@Value("${seguranca.jwt.chave}") String segredoCodificado,
                          @Value("${seguranca.jwt.validade-segundos:900}") long validadeEmSegundos) {
        byte[] bytesDaChave = Base64.getDecoder().decode(segredoCodificado);
        if (bytesDaChave.length < 32) {
            throw new IllegalArgumentException("A chave JWT deve ter pelo menos 256 bits");
        }
        SecretKey chave = new SecretKeySpec(bytesDaChave, "HmacSHA256");
        this.codificadorJwt = new NimbusJwtEncoder(new ImmutableSecret<>(chave));
        if (validadeEmSegundos <= 0) throw new IllegalArgumentException("Validade do JWT deve ser positiva");
        this.validadeEmSegundos = validadeEmSegundos;
    }

    public DadosToken emitir(Authentication autenticacao, boolean trocaSenhaObrigatoria) {
        Instant agora = Instant.now();
        List<String> papeis = autenticacao.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(autoridade -> autoridade.startsWith("ROLE_")).map(autoridade -> autoridade.substring(5)).sorted().toList();
        List<String> escopos = autenticacao.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .filter(autoridade -> !autoridade.startsWith("ROLE_")).sorted().toList();
        JwtClaimsSet reivindicacoes = JwtClaimsSet.builder()
                .issuer("oficina")
                .issuedAt(agora)
                .expiresAt(agora.plusSeconds(validadeEmSegundos))
                .subject(autenticacao.getName())
                .claim("papeis", papeis)
                .claim("scope", String.join(" ", escopos))
                .claim("trocaSenhaObrigatoria", trocaSenhaObrigatoria)
                .build();
        String valorToken = codificadorJwt.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), reivindicacoes)).getTokenValue();
        return new DadosToken(valorToken, "Bearer", validadeEmSegundos, papeis, escopos, trocaSenhaObrigatoria);
    }

    public record DadosToken(String tokenAcesso, String tipoToken, long validadeEmSegundos,
                             List<String> papeis, List<String> escopos, boolean trocaSenhaObrigatoria) { }
}
