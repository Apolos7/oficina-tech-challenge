package br.com.fiap.oficina.adapter.in.security;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Valida tokens com a chave ativa e, opcionalmente, a chave anterior durante uma rotação planejada. */
public final class DecodificadorJwtRotativo implements JwtDecoder {
    private final List<JwtDecoder> decodificadores;

    public DecodificadorJwtRotativo(String chaveAtivaCodificada, String chaveAnteriorCodificada) {
        decodificadores = new ArrayList<>();
        decodificadores.add(criarDecodificador(chaveAtivaCodificada, "SEGREDO_JWT"));
        if (chaveAnteriorCodificada != null && !chaveAnteriorCodificada.isBlank()) {
            decodificadores.add(criarDecodificador(chaveAnteriorCodificada, "SEGREDO_JWT_ANTERIOR"));
        }
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        for (JwtDecoder decodificador : decodificadores) {
            try {
                return decodificador.decode(token);
            } catch (JwtException ignorada) {
                // Tenta a próxima chave; detalhes de assinatura não são enviados ao cliente.
            }
        }
        throw new BadJwtException("Token inválido, expirado ou assinado por chave não aceita.");
    }

    private JwtDecoder criarDecodificador(String chaveCodificada, String variavel) {
        if (chaveCodificada == null || chaveCodificada.isBlank()) {
            throw new IllegalStateException("Configure " + variavel + " com uma chave Base64 de pelo menos 32 bytes.");
        }
        final byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(chaveCodificada);
        } catch (IllegalArgumentException falha) {
            throw new IllegalStateException(variavel + " deve conter uma chave Base64 válida de pelo menos 32 bytes.");
        }
        if (bytes.length < 32) {
            throw new IllegalStateException(variavel + " deve conter uma chave Base64 válida de pelo menos 32 bytes.");
        }
        SecretKey chave = new SecretKeySpec(bytes, "HmacSHA256");
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        decodificador.setJwtValidator(JwtValidators.createDefaultWithIssuer("oficina"));
        return decodificador;
    }
}
