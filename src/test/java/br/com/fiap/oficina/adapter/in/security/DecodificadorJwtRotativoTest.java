package br.com.fiap.oficina.adapter.in.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.JwsHeader;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

import java.time.Instant;
import java.util.Base64;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DecodificadorJwtRotativoTest {
    private static final Authentication AUTENTICACAO = UsernamePasswordAuthenticationToken.authenticated(
            "usuario", null, List.of(new SimpleGrantedAuthority("cliente:consultar")));

    @Test
    void aceitaTokensDaChaveAtivaEDaAnteriorDuranteRotacaoPlanejada() {
        String ativa = chave(1);
        String anterior = chave(2);
        var decodificador = new DecodificadorJwtRotativo(ativa, anterior);
        String tokenAnterior = emitir(anterior, 900);
        String tokenNovo = emitir(ativa, 900);

        assertEquals("usuario", decodificador.decode(tokenAnterior).getSubject());
        assertEquals("usuario", decodificador.decode(tokenNovo).getSubject());
        assertThrows(JwtException.class, () -> new DecodificadorJwtRotativo(ativa, "").decode(tokenAnterior));
    }

    @Test
    void recuperacaoAposComprometimentoRemoveImediatamenteAChaveComprometida() {
        String comprometida = chave(3);
        String substituta = chave(4);
        String tokenComprometido = emitir(comprometida, 900);
        var recuperado = new DecodificadorJwtRotativo(substituta, "");

        assertThrows(JwtException.class, () -> recuperado.decode(tokenComprometido));
        assertEquals("usuario", recuperado.decode(emitir(substituta, 900)).getSubject());
    }

    @Test
    void rejeitaTokenExpiradoMesmoQuandoAAssinaturaUsaUmaChaveAceita() {
        String ativa = chave(5);
        String token = emitirExpirado(ativa);

        assertThrows(JwtException.class, () -> new DecodificadorJwtRotativo(ativa, "").decode(token));
    }

    @Test
    void falhaFechadaParaChavesAusentesInvalidasOuCurtasSemExporOsValores() {
        String segredoCurto = "valor-secreto-curto";
        var ausente = assertThrows(IllegalStateException.class, () -> new DecodificadorJwtRotativo("", ""));
        var base64Invalida = assertThrows(IllegalStateException.class,
                () -> new DecodificadorJwtRotativo(segredoCurto + "!", ""));
        var curta = assertThrows(IllegalStateException.class,
                () -> new DecodificadorJwtRotativo(Base64.getEncoder().encodeToString(new byte[16]), ""));

        assertTrue(!ausente.getMessage().contains(segredoCurto));
        assertTrue(!base64Invalida.getMessage().contains(segredoCurto));
        assertTrue(!curta.getMessage().contains(segredoCurto));
    }

    private static String emitir(String chave, long validade) {
        return new EmissorDeToken(chave, validade).emitir(AUTENTICACAO, false).tokenAcesso();
    }

    private static String emitirExpirado(String chaveCodificada) {
        byte[] bytes = Base64.getDecoder().decode(chaveCodificada);
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(new javax.crypto.spec.SecretKeySpec(bytes, "HmacSHA256")));
        Instant expiracao = Instant.now().minusSeconds(3600);
        var claims = JwtClaimsSet.builder().issuer("oficina").subject("usuario")
                .issuedAt(expiracao.minusSeconds(900)).expiresAt(expiracao).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static String chave(int valor) {
        byte[] bytes = new byte[32];
        java.util.Arrays.fill(bytes, (byte) valor);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
