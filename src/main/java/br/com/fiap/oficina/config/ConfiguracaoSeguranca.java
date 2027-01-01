package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.in.security.EmissorDeToken;
import br.com.fiap.oficina.adapter.out.security.ServicoDeContasJdbc;
import br.com.fiap.oficina.adapter.out.security.CodificadorDeSenhaBCrypt;
import br.com.fiap.oficina.adapter.out.persistence.RepositorioContasJdbc;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import br.com.fiap.oficina.application.port.out.RepositorioContas;
import br.com.fiap.oficina.application.seguranca.GestaoContasCoordenacao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;
import java.util.List;

@Configuration
@EnableMethodSecurity(securedEnabled = true)
class ConfiguracaoSeguranca {
    @Bean
    RepositorioContas repositorioContas(JdbcTemplate jdbc) {
        return new RepositorioContasJdbc(jdbc);
    }

    @Bean
    CodificadorDeSenha codificadorDeSenha(PasswordEncoder codificador) {
        return new CodificadorDeSenhaBCrypt(codificador);
    }

    @Bean
    GestaoContas gestaoContas(RepositorioContas repositorio, CodificadorDeSenha codificador) {
        return new GestaoContasCoordenacao(repositorio, codificador);
    }

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE)
    ApplicationRunner provisionarAdministradorInicial(RepositorioContas contas,
                                                       GestaoContas gestao,
                                                       @Value("${seguranca.conta-inicial.nome-usuario:}") String nomeUsuario,
                                                       @Value("${seguranca.conta-inicial.senha:}") String senha) {
        return argumentos -> {
            if (nomeUsuario.isBlank() && senha.isBlank()) return;
            if (nomeUsuario.isBlank() || senha.isBlank()) {
                throw new IllegalStateException("Configure o usuário e a senha do administrador inicial juntos");
            }
            try {
                if (!contas.existeAdministrador()) gestao.criar(nomeUsuario, senha, List.of("ADMINISTRADOR"));
            } catch (DataAccessException indisponibilidadeDoEsquema) {
                // Uma falha de migrations deve deixar a aplicação disponível para diagnóstico.
            }
        };
    }

    @Bean
    UserDetailsService servicoDeAutenticacaoDeContas(JdbcTemplate jdbc) {
        return new ServicoDeContasJdbc(jdbc);
    }

    @Bean
    PasswordEncoder codificadorDeSenhaDeAcesso() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager gerenciadorDeAutenticacao(AuthenticationConfiguration configuracao) throws Exception {
        return configuracao.getAuthenticationManager();
    }

    @Bean
    EmissorDeToken emissorDeToken(@Value("${seguranca.jwt.chave}") String segredo,
                                  @Value("${seguranca.jwt.validade-segundos:900}") long validadeEmSegundos) {
        return new EmissorDeToken(segredo, validadeEmSegundos);
    }

    @Bean
    JwtDecoder decodificadorJwt(@Value("${seguranca.jwt.chave}") String segredoCodificado) {
        SecretKey chave = new SecretKeySpec(Base64.getDecoder().decode(segredoCodificado), "HmacSHA256");
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> validador =
                new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer("oficina"));
        decodificador.setJwtValidator(validador);
        return decodificador;
    }

    @Bean
    JwtAuthenticationConverter conversorDeAutenticacaoJwt() {
        JwtGrantedAuthoritiesConverter conversorDeAutoridades = new JwtGrantedAuthoritiesConverter();
        conversorDeAutoridades.setAuthorityPrefix("");
        conversorDeAutoridades.setAuthoritiesClaimName("scope");
        JwtAuthenticationConverter conversorDeAutenticacao = new JwtAuthenticationConverter();
        conversorDeAutenticacao.setJwtGrantedAuthoritiesConverter(conversorDeAutoridades);
        return conversorDeAutenticacao;
    }

    @Bean
    @Order(1)
    SecurityFilterChain cadeiaDeSegurancaDaApi(HttpSecurity http,
                                               JwtAuthenticationConverter conversorDeAutenticacaoJwt)
            throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(autorizacao -> autorizacao
                        .requestMatchers(EndpointRequest.to("health")).permitAll()
                        .requestMatchers("/api/autenticacao/login").permitAll()
                        .requestMatchers("/api/administracao/migrations/**").hasAuthority("migration:gerenciar")
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(recurso -> recurso.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(conversorDeAutenticacaoJwt)))
                .build();
    }
}
