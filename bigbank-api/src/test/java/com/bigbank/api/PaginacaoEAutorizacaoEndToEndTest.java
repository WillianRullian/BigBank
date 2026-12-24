package com.bigbank.api;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bigbank_pag_auth_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Paginação e autorização cruzada (Milestone 2)")
class PaginacaoEAutorizacaoEndToEndTest {

    @Autowired
    private MockMvc mvc;

    private final ObjectMapper mapper = new ObjectMapper()
            .findAndRegisterModules()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    private JsonNode login(String identificador, String senha) throws Exception {
        String body = mapper.writeValueAsString(Map.of("identificador", identificador, "senha", senha));
        String resp = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(resp);
    }

    private JsonNode getJson(String url, String token) throws Exception {
        String resp = mvc.perform(get(url)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(resp);
    }

    private JsonNode postJson(String url, String token, Object payload, int expectedStatus) throws Exception {
        String body = mapper.writeValueAsString(payload);
        String resp = mvc.perform(post(url)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is(expectedStatus))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(resp);
    }

    private JsonNode getJsonComStatus(String url, String token, int expectedStatus) throws Exception {
        String resp = mvc.perform(get(url)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().is(expectedStatus))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(resp);
    }

    private JsonNode encontrarPorTipo(JsonNode arrayNode, String tipoEsperado) {
        for (JsonNode item : arrayNode) {
            if (tipoEsperado.equals(item.get("tipo").asText())) {
                return item;
            }
        }
        throw new AssertionError("Elemento com tipo '" + tipoEsperado + "' não encontrado em: " + arrayNode);
    }

    private void assertAcessoNegado(JsonNode problem) {
        assertThat(problem.get("status").asInt()).isEqualTo(403);
        assertThat(problem.get("type").asText()).endsWith("/acesso-negado");
    }

    @Test
    @Order(1)
    @DisplayName("deve fatiar corretamente o extrato da conta corrente com 6 lançamentos")
    void devePaginarExtratoContaCorrente() throws Exception {
        JsonNode clienteLogin = login("teste@bigbank.dev", "Teste@BigBank2026");
        String clienteToken = clienteLogin.get("accessToken").asText();
        String clienteId = clienteLogin.get("usuario").get("id").asText();

        JsonNode contas = getJson("/api/v1/contas/cliente/" + clienteId, clienteToken);
        long ccNumero = encontrarPorTipo(contas, "CONTA_CORRENTE").get("numeroConta").asLong();

        Set<String> idsColetados = new HashSet<>();

        JsonNode p0 = getJson("/api/v1/contas/" + ccNumero + "/extrato?page=0&size=2", clienteToken);
        assertThat(p0.get("itens")).hasSize(2);
        assertThat(p0.get("pagina").asInt()).isEqualTo(0);
        assertThat(p0.get("tamanho").asInt()).isEqualTo(2);
        assertThat(p0.get("totalElementos").asLong()).isEqualTo(6L);
        assertThat(p0.get("totalPaginas").asInt()).isEqualTo(3);
        assertThat(p0.get("possuiProxima").asBoolean()).isTrue();
        assertThat(p0.get("possuiAnterior").asBoolean()).isFalse();
        p0.get("itens").forEach(i -> idsColetados.add(i.get("id").asText()));

        JsonNode p1 = getJson("/api/v1/contas/" + ccNumero + "/extrato?page=1&size=2", clienteToken);
        assertThat(p1.get("itens")).hasSize(2);
        assertThat(p1.get("pagina").asInt()).isEqualTo(1);
        assertThat(p1.get("tamanho").asInt()).isEqualTo(2);
        assertThat(p1.get("totalElementos").asLong()).isEqualTo(6L);
        assertThat(p1.get("totalPaginas").asInt()).isEqualTo(3);
        assertThat(p1.get("possuiProxima").asBoolean()).isTrue();
        assertThat(p1.get("possuiAnterior").asBoolean()).isTrue();
        p1.get("itens").forEach(i -> idsColetados.add(i.get("id").asText()));

        JsonNode p2 = getJson("/api/v1/contas/" + ccNumero + "/extrato?page=2&size=2", clienteToken);
        assertThat(p2.get("itens")).hasSize(2);
        assertThat(p2.get("pagina").asInt()).isEqualTo(2);
        assertThat(p2.get("tamanho").asInt()).isEqualTo(2);
        assertThat(p2.get("totalElementos").asLong()).isEqualTo(6L);
        assertThat(p2.get("totalPaginas").asInt()).isEqualTo(3);
        assertThat(p2.get("possuiProxima").asBoolean()).isFalse();
        assertThat(p2.get("possuiAnterior").asBoolean()).isTrue();
        p2.get("itens").forEach(i -> idsColetados.add(i.get("id").asText()));

        assertThat(idsColetados).hasSize(6);

        JsonNode p3 = getJson("/api/v1/contas/" + ccNumero + "/extrato?page=3&size=2", clienteToken);
        assertThat(p3.get("itens")).isEmpty();
        assertThat(p3.get("totalElementos").asLong()).isEqualTo(6L);
        assertThat(p3.get("totalPaginas").asInt()).isEqualTo(3);
        assertThat(p3.get("possuiProxima").asBoolean()).isFalse();
        assertThat(p3.get("possuiAnterior").asBoolean()).isTrue();
    }

    @Test
    @Order(2)
    @DisplayName("deve paginar listagens de produtos e contas para GESTOR")
    void devePaginarProdutosEContasComoGestor() throws Exception {
        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();

        JsonNode produtos = getJson("/api/v1/produtos?page=0&size=2", adminToken);
        assertThat(produtos.get("itens")).hasSize(2);
        assertThat(produtos.get("pagina").asInt()).isEqualTo(0);
        assertThat(produtos.get("tamanho").asInt()).isEqualTo(2);
        assertThat(produtos.get("totalElementos").asLong()).isEqualTo(4L);
        assertThat(produtos.get("totalPaginas").asInt()).isEqualTo(2);
        assertThat(produtos.get("possuiProxima").asBoolean()).isTrue();
        assertThat(produtos.get("possuiAnterior").asBoolean()).isFalse();

        JsonNode contas = getJson("/api/v1/contas?page=0&size=1", adminToken);
        assertThat(contas.get("itens")).hasSize(1);
        assertThat(contas.get("pagina").asInt()).isEqualTo(0);
        assertThat(contas.get("tamanho").asInt()).isEqualTo(1);
        assertThat(contas.get("totalElementos").asLong()).isEqualTo(2L);
        assertThat(contas.get("totalPaginas").asInt()).isEqualTo(2);
        assertThat(contas.get("possuiProxima").asBoolean()).isTrue();
        assertThat(contas.get("possuiAnterior").asBoolean()).isFalse();
    }

    @ParameterizedTest
    @Order(3)
    @ValueSource(strings = {
            "page=-1&size=2",
            "page=0&size=0",
            "page=0&size=101",
            "page=abc&size=2"
    })
    @DisplayName("deve retornar HTTP 400 RFC 9457 para parâmetros de paginação inválidos")
    void deveRejeitarParametrosPaginacaoInvalidos(String query) throws Exception {
        JsonNode clienteLogin = login("teste@bigbank.dev", "Teste@BigBank2026");
        String clienteToken = clienteLogin.get("accessToken").asText();
        String clienteId = clienteLogin.get("usuario").get("id").asText();

        JsonNode contas = getJson("/api/v1/contas/cliente/" + clienteId, clienteToken);
        long ccNumero = encontrarPorTipo(contas, "CONTA_CORRENTE").get("numeroConta").asLong();

        JsonNode problem = getJsonComStatus("/api/v1/contas/" + ccNumero + "/extrato?" + query, clienteToken, 400);
        assertThat(problem.get("status").asInt()).isEqualTo(400);
        assertThat(problem.get("type").asText()).contains("/errors/");
    }

    @Test
    @Order(4)
    @DisplayName("deve rejeitar com HTTP 403 acesso cruzado entre clientes sem mutar estado")
    void deveRejeitarAcessoCruzadoEntreClientesSemMutacao() throws Exception {
        String adminToken = login("admin.bigbank", "Admin@BigBank2026").get("accessToken").asText();

        // Recupera recursos do Cliente 1 (seed)
        JsonNode cliente1Login = login("teste@bigbank.dev", "Teste@BigBank2026");
        String cliente1Token = cliente1Login.get("accessToken").asText();
        String cliente1Id = cliente1Login.get("usuario").get("id").asText();

        JsonNode contas1 = getJson("/api/v1/contas/cliente/" + cliente1Id, cliente1Token);
        JsonNode cc1Node = encontrarPorTipo(contas1, "CONTA_CORRENTE");
        long cc1 = cc1Node.get("numeroConta").asLong();
        BigDecimal saldoInicialCc1 = cc1Node.get("saldo").decimalValue();

        JsonNode produtos1 = getJson("/api/v1/produtos/cliente/" + cliente1Id, cliente1Token);
        JsonNode cartao1Node = encontrarPorTipo(produtos1, "CARTAO_CREDITO");
        String cartao1 = cartao1Node.get("id").asText();
        BigDecimal faturaInicialCartao1 = cartao1Node.get("faturaAtual").decimalValue();

        JsonNode emp1Node = encontrarPorTipo(produtos1, "EMPRESTIMO");
        String emp1 = emp1Node.get("id").asText();
        int parcelasPagasInicialEmp1 = emp1Node.get("parcelasPagas").asInt();

        String inv1 = encontrarPorTipo(produtos1, "INVESTIMENTO").get("id").asText();

        // Provisiona Cliente 2, conta corrente e cartão via GESTOR
        JsonNode cliente2 = postJson("/api/v1/clientes", adminToken, Map.of(
                "nome", "João Segundo Cliente",
                "cpf", "39053344705",
                "dataNascimento", "1990-03-20",
                "endereco", "Rua das Flores, 42 - Campinas, SP",
                "telefone", "(19) 98888-7777",
                "email", "joao.segundo@bigbank.dev",
                "senha", "Joao@BigBank2026"
        ), 201);
        String cliente2Id = cliente2.get("id").asText();

        JsonNode cc2Node = postJson("/api/v1/contas/corrente", adminToken, Map.of(
                "clienteId", cliente2Id,
                "limiteChequeEspecial", new BigDecimal("500.00"),
                "taxaManutencaoMensal", new BigDecimal("15.00")
        ), 201);
        long cc2 = cc2Node.get("numeroConta").asLong();

        postJson("/api/v1/contas/" + cc2 + "/depositos", adminToken, Map.of(
                "valor", new BigDecimal("1000.00")
        ), 200);

        JsonNode cartao2Node = postJson("/api/v1/produtos/cartoes", adminToken, Map.of(
                "clienteId", cliente2Id,
                "validade", YearMonth.now().plusYears(3).toString(),
                "limiteTotal", new BigDecimal("3000.00")
        ), 201);
        String cartao2 = cartao2Node.get("id").asText();

        postJson("/api/v1/produtos/cartoes/" + cartao2 + "/compras", adminToken, Map.of(
                "valor", new BigDecimal("200.00")
        ), 200);

        // Login como Cliente 2
        String cliente2Token = login("joao.segundo@bigbank.dev", "Joao@BigBank2026").get("accessToken").asText();

        // Tentativas de acesso cruzado -> todas devem retornar 403 (/acesso-negado)
        assertAcessoNegado(postJson("/api/v1/contas/" + cc1 + "/depositos", cliente2Token, Map.of(
                "valor", new BigDecimal("100.00")
        ), 403));

        assertAcessoNegado(postJson("/api/v1/contas/" + cc1 + "/saques", cliente2Token, Map.of(
                "valor", new BigDecimal("50.00")
        ), 403));

        assertAcessoNegado(postJson("/api/v1/contas/transferencias", cliente2Token, Map.of(
                "contaOrigem", cc1,
                "contaDestino", cc2,
                "valor", new BigDecimal("100.00"),
                "descricao", "Tentativa indevida"
        ), 403));

        assertAcessoNegado(getJsonComStatus("/api/v1/contas/" + cc1 + "/extrato", cliente2Token, 403));

        assertAcessoNegado(postJson("/api/v1/produtos/cartoes/" + cartao1 + "/compras", cliente2Token, Map.of(
                "valor", new BigDecimal("150.00")
        ), 403));

        assertAcessoNegado(postJson("/api/v1/produtos/cartoes/" + cartao1 + "/pagamentos", cliente2Token, Map.of(
                "numeroContaPagamento", cc2,
                "valor", new BigDecimal("100.00")
        ), 403));

        // Cartão do Cliente 2 pago com conta do Cliente 1 -> também 403
        assertAcessoNegado(postJson("/api/v1/produtos/cartoes/" + cartao2 + "/pagamentos", cliente2Token, Map.of(
                "numeroContaPagamento", cc1,
                "valor", new BigDecimal("100.00")
        ), 403));

        assertAcessoNegado(postJson("/api/v1/produtos/emprestimos/" + emp1 + "/parcelas", cliente2Token, Map.of(), 403));

        assertAcessoNegado(getJsonComStatus(
                "/api/v1/produtos/investimentos/" + inv1 + "/projecao?meses=12", cliente2Token, 403));

        // Verifica que saldo da conta e fatura do cartão (e empréstimo) do Cliente 1 permaneceram intactos
        JsonNode cc1Apos = getJson("/api/v1/contas/" + cc1, cliente1Token);
        assertThat(cc1Apos.get("saldo").decimalValue()).isEqualByComparingTo(saldoInicialCc1);

        JsonNode cartao1Apos = getJson("/api/v1/produtos/" + cartao1, cliente1Token);
        assertThat(cartao1Apos.get("faturaAtual").decimalValue()).isEqualByComparingTo(faturaInicialCartao1);

        JsonNode emp1Apos = getJson("/api/v1/produtos/" + emp1, cliente1Token);
        assertThat(emp1Apos.get("parcelasPagas").asInt()).isEqualTo(parcelasPagasInicialEmp1);
    }
}
