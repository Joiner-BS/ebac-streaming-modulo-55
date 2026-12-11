package br.com.ebac.streaming.config;

import br.com.ebac.streaming.usuario.Usuario;
import br.com.ebac.streaming.usuario.UsuarioRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.web.savedrequest.NullRequestCache;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

@Configuration
public class SegurancaConfig {

    @Bean
    public UserDetailsService userDetailsService(
            UsuarioRepository usuarioRepository
    ) {
        return emailInformado -> {
            String email = emailInformado.toLowerCase(Locale.ROOT);

            Usuario usuario = usuarioRepository.findByEmail(email)
                    .orElseThrow(() ->
                            new UsernameNotFoundException("Usuário não encontrado.")
                    );

            // O login é pesquisado pelo e-mail, mas a sessão identifica o usuário
            // pelo ID. Reutilizar um e-mail não reutiliza uma identidade antiga.
            return User.withUsername(usuario.getId().toString())
                    .password(usuario.getSenhaHash())
                    .roles(usuario.getTipo().name())
                    .build();
        };
    }

    @Bean
    public AuthenticationManager authenticationManager(
            UserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {
        // Utiliza o BCrypt já configurado em SenhaConfig.
        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return new ProviderManager(provider);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        // Armazena a autenticação na sessão HTTP.
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public HttpSessionCsrfTokenRepository csrfTokenRepository() {
        HttpSessionCsrfTokenRepository repository =
                new HttpSessionCsrfTokenRepository();

        repository.setHeaderName("X-CSRF-TOKEN");

        return repository;
    }

    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(
            HttpSessionCsrfTokenRepository csrfTokenRepository
    ) {
        // O login troca o identificador da sessão e remove o token CSRF anterior.
        // O cliente deverá buscar um novo token depois de se autenticar.
        return new CompositeSessionAuthenticationStrategy(
                List.of(
                        new ChangeSessionIdAuthenticationStrategy(),
                        new CsrfAuthenticationStrategy(csrfTokenRepository)
                )
        );
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository,
            HttpSessionCsrfTokenRepository csrfTokenRepository
    ) throws Exception {

        http
                // Mantém o CSRF habilitado, inclusive no login e no cadastro.
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                )

                // O controller de login salvará explicitamente a autenticação.
                .securityContext(context -> context
                        .securityContextRepository(securityContextRepository)
                        .requireExplicitSave(true)
                )

                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                )

                // Uma API responde com status HTTP, sem guardar destinos
                // para redirecionar o usuário depois do login.
                .requestCache(cache -> cache
                        .requestCache(new NullRequestCache())
                )

                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.GET, "/auth/csrf").permitAll()
                        .requestMatchers(
                                HttpMethod.POST,
                                "/auth/login",
                                "/contas"
                        ).permitAll()
                        .anyRequest().authenticated()
                )

                // A autenticação será feita pelo endpoint JSON.
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())

                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                escreverErro(
                                        response,
                                        HttpServletResponse.SC_UNAUTHORIZED,
                                        "Autenticação necessária."
                                )
                        )
                        .accessDeniedHandler((request, response, exception) ->
                                escreverErro(
                                        response,
                                        HttpServletResponse.SC_FORBIDDEN,
                                        "Acesso negado ou token CSRF inválido."
                                )
                        )
                )

                // O logout também exige um POST com token CSRF válido.
                .logout(logout -> logout
                        .logoutUrl("/auth/logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpServletResponse.SC_NO_CONTENT)
                        )
                );

        return http.build();
    }

    // Erros produzidos pelos filtros são escritos antes de chegar ao controller.
    private static void escreverErro(
            HttpServletResponse response,
            int status,
            String mensagem
    ) throws IOException {

        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json");

        // As mensagens utilizadas aqui são constantes definidas nesta classe.
        response.getWriter().write(
                "{\"mensagem\":\"" + mensagem + "\"}"
        );
    }
}