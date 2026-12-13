package com.bigbank.api.security;

import com.bigbank.domain.model.usuario.PerfilAcesso;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class AutenticacaoHelper {

    public UUID extrairUsuarioId(Authentication authentication) {
        Jwt jwt = extrairJwt(authentication);
        return UUID.fromString(jwt.getSubject());
    }

    public PerfilAcesso extrairPerfil(Authentication authentication) {
        Jwt jwt = extrairJwt(authentication);
        return PerfilAcesso.valueOf(jwt.getClaimAsString("perfil"));
    }

    public void exigirAcessoAoTitular(Authentication authentication, UUID titularId) {
        if (extrairPerfil(authentication) == PerfilAcesso.GESTOR) {
            return;
        }
        UUID usuarioId = extrairUsuarioId(authentication);
        if (!usuarioId.equals(titularId)) {
            throw new AccessDeniedException("Acesso negado ao recurso de outro titular.");
        }
    }

    private static Jwt extrairJwt(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new AccessDeniedException("Token JWT ausente ou inválido.");
        }
        return jwt;
    }
}
