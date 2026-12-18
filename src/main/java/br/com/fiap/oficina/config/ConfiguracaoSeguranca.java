package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.in.security.TokenIssuer;
import br.com.fiap.oficina.adapter.out.security.JdbcContaService;
import br.com.fiap.oficina.adapter.out.security.CodificadorDeSenhaBCrypt;
import br.com.fiap.oficina.adapter.out.persistence.RepositorioContasJdbc;
import br.com.fiap.oficina.application.port.in.GestaoContas;
import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import br.com.fiap.oficina.application.port.out.RepositorioContas;
import br.com.fiap.oficina.application.seguranca.GestaoContasCoordenacao;
import org.springframework.beans.factory.annotation.Value;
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
    CodificadorDeSenha codificadorDeSenha(PasswordEncoder encoder) {
        return new CodificadorDeSenhaBCrypt(encoder);
    }

    @Bean
    GestaoContas gestaoContas(RepositorioContas contas, CodificadorDeSenha codificador) {
        return new GestaoContasCoordenacao(contas, codificador);
    }

    @Bean
    ApplicationRunner provisionarAdministradorInicial(RepositorioContas contas,
                                                       GestaoContas gestao,
                                                       @Value("${security.bootstrap.username:}") String username,
                                                       @Value("${security.bootstrap.password:}") String password) {
        return args -> {
            if (username.isBlank() && password.isBlank()) return;
            if (username.isBlank() || password.isBlank()) {
                throw new IllegalStateException("Configure o usuário e a senha do administrador inicial juntos");
            }
            if (!contas.existeAdministrador()) gestao.criar(username, password, List.of("ADMINISTRADOR"));
        };
    }

    @Bean
    UserDetailsService contas(JdbcTemplate jdbc) {
        return new JdbcContaService(jdbc);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    TokenIssuer tokenIssuer(@Value("${security.jwt.secret}") String secret,
                            @Value("${security.jwt.validity-seconds:900}") long validitySeconds) {
        return new TokenIssuer(secret, validitySeconds);
    }

    @Bean
    JwtDecoder jwtDecoder(@Value("${security.jwt.secret}") String encodedSecret) {
        SecretKey key = new SecretKeySpec(Base64.getDecoder().decode(encodedSecret), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> validator =
                new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer("oficina"));
        decoder.setJwtValidator(validator);
        return decoder;
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthorityPrefix("");
        authorities.setAuthoritiesClaimName("scope");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurityFilterChain(HttpSecurity http,
                                               JwtAuthenticationConverter jwtAuthenticationConverter)
            throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/actuator/health/**", "/api/auth/login").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resource -> resource.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }
}
