package br.com.fiap.oficina.config;

import br.com.fiap.oficina.adapter.in.security.TokenIssuer;
import br.com.fiap.oficina.adapter.out.security.JdbcContaProfissionalService;
import br.com.fiap.oficina.adapter.out.security.CodificadorDeSenhaBCrypt;
import br.com.fiap.oficina.adapter.out.persistence.RepositorioContasProfissionaisJdbc;
import br.com.fiap.oficina.application.port.in.GestaoContasProfissionais;
import br.com.fiap.oficina.application.port.out.CodificadorDeSenha;
import br.com.fiap.oficina.application.port.out.RepositorioContasProfissionais;
import br.com.fiap.oficina.application.seguranca.GestaoContasProfissionaisCoordenacao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
class ConfiguracaoSeguranca {
    @Bean
    RepositorioContasProfissionais repositorioContasProfissionais(JdbcTemplate jdbc) {
        return new RepositorioContasProfissionaisJdbc(jdbc);
    }

    @Bean
    CodificadorDeSenha codificadorDeSenha(PasswordEncoder encoder) {
        return new CodificadorDeSenhaBCrypt(encoder);
    }

    @Bean
    GestaoContasProfissionais gestaoContasProfissionais(RepositorioContasProfissionais contas,
                                                       CodificadorDeSenha codificador) {
        return new GestaoContasProfissionaisCoordenacao(contas, codificador);
    }

    @Bean
    ApplicationRunner provisionarAdministradorInicial(RepositorioContasProfissionais contas,
                                                       GestaoContasProfissionais gestao,
                                                       @Value("${security.bootstrap.username:}") String username,
                                                       @Value("${security.bootstrap.password:}") String password) {
        return args -> {
            if (username.isBlank() && password.isBlank()) return;
            if (username.isBlank() || password.isBlank()) {
                throw new IllegalStateException("Configure o usuário e a senha do administrador inicial juntos");
            }
            if (!contas.existeAdministrador()) gestao.criar(username, password, java.util.List.of("ADMINISTRADOR"));
        };
    }

    @Bean
    UserDetailsService contasProfissionais(JdbcTemplate jdbc) {
        return new JdbcContaProfissionalService(jdbc);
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
        OAuth2TokenValidator<org.springframework.security.oauth2.jwt.Jwt> validator =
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
                        .requestMatchers(HttpMethod.POST, "/api/admin/users").hasAuthority("user:create")
                        .requestMatchers(HttpMethod.GET, "/api/admin/users").hasAuthority("user:read")
                        .requestMatchers(HttpMethod.POST, "/api/clientes").hasAuthority("cliente:create")
                        .requestMatchers(HttpMethod.GET, "/api/clientes/**").hasAuthority("cliente:read")
                        .requestMatchers(HttpMethod.POST, "/api/clientes/*/veiculos").hasAuthority("veiculo:create")
                        .requestMatchers(HttpMethod.PUT, "/api/clientes/*/veiculos/*").hasAuthority("veiculo:update")
                        .requestMatchers(HttpMethod.GET, "/api/veiculos/**").hasAuthority("veiculo:read")
                        .requestMatchers(HttpMethod.POST, "/api/servicos").hasAuthority("servico:create")
                        .requestMatchers(HttpMethod.GET, "/api/servicos/**").hasAuthority("servico:read")
                        .requestMatchers(HttpMethod.PUT, "/api/servicos/*").hasAuthority("servico:update")
                        .requestMatchers(HttpMethod.DELETE, "/api/servicos/*").hasAuthority("servico:delete")
                        .requestMatchers(HttpMethod.POST, "/api/estoque").hasAuthority("estoque:create")
                        .requestMatchers(HttpMethod.GET, "/api/estoque/*/pendencias").hasAuthority("purchase:read")
                        .requestMatchers(HttpMethod.GET, "/api/estoque/**").hasAuthority("estoque:read")
                        .requestMatchers(HttpMethod.PUT, "/api/estoque/*").hasAuthority("estoque:update")
                        .requestMatchers(HttpMethod.POST, "/api/estoque/*/entradas").hasAuthority("estoque:entry")
                        .requestMatchers(HttpMethod.DELETE, "/api/estoque/*").hasAuthority("estoque:delete")
                        .requestMatchers(HttpMethod.GET, "/api/pedidos-compra/**")
                        .hasAuthority("purchase:read")
                        .requestMatchers(HttpMethod.POST, "/api/pedidos-compra").hasAuthority("purchase:create")
                        .requestMatchers(HttpMethod.POST, "/api/pedidos-compra/*/recebimento")
                        .hasAuthority("purchase:receive")
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico/*/orcamento/aprovacao",
                                "/api/ordens-servico/*/orcamento/reprovacao",
                                "/api/ordens-servico/*/servicos/*/aprovacao",
                                "/api/ordens-servico/*/servicos/*/recusa").denyAll()
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico").hasAuthority("ordem:receive")
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico/*/servicos").hasAuthority("ordem:receive")
                        .requestMatchers(HttpMethod.GET, "/api/ordens-servico/**").hasAuthority("ordem:read")
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico/*/entrega").hasAuthority("ordem:deliver")
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico/*/encerramento").hasAuthority("ordem:close")
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico/*/finalizacao",
                                "/api/ordens-servico/*/servicos/*/conclusao").hasAuthority("ordem:finish")
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico/*/execucao",
                                "/api/ordens-servico/*/servicos/*/execucao",
                                "/api/ordens-servico/*/servicos/*/itens/*/consumo").hasAuthority("ordem:execute")
                        .requestMatchers(HttpMethod.POST, "/api/ordens-servico/*/diagnostico",
                                "/api/ordens-servico/*/diagnostico-adicional",
                                "/api/ordens-servico/*/servicos-adicionais",
                                "/api/ordens-servico/*/orcamento",
                                "/api/ordens-servico/*/servicos/*/itens").hasAuthority("ordem:diagnose")
                        .requestMatchers(HttpMethod.DELETE, "/api/ordens-servico/*/servicos/*/itens/*")
                        .hasAuthority("ordem:diagnose")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(resource -> resource.jwt(jwt ->
                        jwt.jwtAuthenticationConverter(jwtAuthenticationConverter)))
                .build();
    }
}
