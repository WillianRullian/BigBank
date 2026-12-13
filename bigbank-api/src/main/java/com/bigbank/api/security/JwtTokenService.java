package com.bigbank.api.security;

import com.bigbank.api.config.BigBankProperties;
import com.bigbank.application.dto.UsuarioAutenticado;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final long expirationMinutes;

    public JwtTokenService(JwtEncoder jwtEncoder, Clock clock, BigBankProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.expirationMinutes = properties.security().jwt().expirationMinutes();
    }

    public TokenEmitido gerarToken(UsuarioAutenticado usuario) {
        Instant agora = Instant.now(clock);
        Instant expiraEm = agora.plus(expirationMinutes, ChronoUnit.MINUTES);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("bigbank-api")
                .issuedAt(agora)
                .expiresAt(expiraEm)
                .subject(usuario.id().toString())
                .claim("identificador", usuario.identificador())
                .claim("nome", usuario.nome())
                .claim("perfil", usuario.perfil().name())
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenEmitido(token, expiraEm);
    }

    public record TokenEmitido(String accessToken, Instant expiresAt) {
    }
}
