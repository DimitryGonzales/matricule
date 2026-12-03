package br.edu.matricule.seguranca;

import java.util.List;

import jakarta.servlet.DispatcherType;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import br.edu.matricule.web.ProblemaApi;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class SegurancaWeb {

    @Bean
    CsrfTokenRepository tokensCsrf() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    SecurityContextRepository contextoDeSessao() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    SessionAuthenticationStrategy renovarSessao(CsrfTokenRepository tokensCsrf) {
        return new CompositeSessionAuthenticationStrategy(List.of(
            new ChangeSessionIdAuthenticationStrategy(),
            new CsrfAuthenticationStrategy(tokensCsrf)
        ));
    }

    @Bean
    SecurityFilterChain filtroDeSeguranca(
        HttpSecurity http,
        CsrfTokenRepository tokensCsrf,
        SecurityContextRepository contextoDeSessao,
        ObjectMapper json
    ) {
        return http
            .csrf(csrf -> csrf.csrfTokenRepository(tokensCsrf))
            .securityContext(contexto -> contexto.securityContextRepository(contextoDeSessao))
            .requestCache(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(rotas -> rotas
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers("/", "/index.html", "/login", "/cadastro", "/aluno", "/professor", "/secretaria",
                    "/assets/**", "/health").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/csrf").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/sessao").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/cadastro").permitAll()
                .requestMatchers("/api/aluno/**").hasRole("ALUNO")
                .requestMatchers("/api/professor/**").hasRole("PROFESSOR")
                .requestMatchers("/api/secretaria/**").hasRole("SECRETARIA")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().denyAll())
            .exceptionHandling(erros -> erros
                .authenticationEntryPoint((pedido, resposta, erro) ->
                    ProblemaApi.SESSAO_NECESSARIA.escrever(resposta, json))
                .accessDeniedHandler((pedido, resposta, erro) -> {
                    var problema = erro instanceof CsrfException
                        ? ProblemaApi.CSRF_INVALIDO : ProblemaApi.ACESSO_NEGADO;
                    problema.escrever(resposta, json);
                }))
            .build();
    }
}
