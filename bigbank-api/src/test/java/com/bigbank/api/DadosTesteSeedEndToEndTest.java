package com.bigbank.api;

import com.bigbank.api.config.DadosTesteSeedRunner;
import com.bigbank.application.port.ClienteRepository;
import com.bigbank.application.port.ContaRepository;
import com.bigbank.application.port.GestorRepository;
import com.bigbank.application.port.ProdutoRepository;
import com.bigbank.application.port.TransacaoRepository;
import com.bigbank.domain.model.conta.Conta;
import com.bigbank.domain.model.conta.ContaCorrente;
import com.bigbank.domain.model.conta.ContaPoupanca;
import com.bigbank.domain.model.usuario.Cliente;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:bigbank_seed_e2e_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@DisplayName("Seed idempotente de dados de desenvolvimento (perfil dev)")
class DadosTesteSeedEndToEndTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private DadosTesteSeedRunner dadosTesteSeedRunner;

    @Autowired
    private GestorRepository gestorRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ContaRepository contaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private TransacaoRepository transacaoRepository;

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

    private JsonNode encontrarPorTipo(JsonNode arrayNode, String tipoEsperado) {
        for (JsonNode item : arrayNode) {
            if (tipoEsperado.equals(item.get("tipo").asText())) {
                return item;
            }
        }
        throw new AssertionError("Elemento com tipo '" + tipoEsperado + "' não encontrado em: " + arrayNode);
    }

    private List<String> extrairTipos(JsonNode arrayNode) {
        List<String> tipos = new ArrayList<>();
        for (JsonNode item : arrayNode) {
            tipos.add(item.get("tipo").asText());
        }
        return tipos;
    }

    @Test
    @DisplayName("deve provisionar gestor admin, cliente de teste e portfólio completo no perfil dev")
    void deveProvisionarAdminClienteEPortfolioCompletoNoPerfilDev() throws Exception {
        // 1. Login do administrador via credenciais padrão do perfil dev
        JsonNode adminLogin = login("admin.bigbank", "Admin@BigBank2026");
        String adminToken = adminLogin.get("accessToken").asText();
        assertThat(adminToken).isNotBlank();
        assertThat(adminToken.split("\\.")).hasSize(3);
        assertThat(adminLogin.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(adminLogin.get("usuario").get("perfil").asText()).isEqualTo("GESTOR");
        assertThat(adminLogin.get("usuario").get("identificador").asText()).isEqualTo("admin.bigbank");

        // Token JWT do admin é aceito em endpoint exclusivo de GESTOR e perfil completo do cliente está intacto (UTF-8)
        JsonNode clientes = getJson("/api/v1/clientes", adminToken).get("itens");
        assertThat(clientes).hasSize(1);
        JsonNode clienteListado = clientes.get(0);
        assertThat(clienteListado.get("nome").asText()).isEqualTo("Maria Clara Teste");
        assertThat(clienteListado.get("cpfFormatado").asText()).isEqualTo("529.982.247-25");
        assertThat(clienteListado.get("dataNascimento").asText()).isEqualTo("1994-06-15");
        assertThat(clienteListado.get("endereco").asText()).isEqualTo("Av. Paulista, 1000 - São Paulo, SP");
        assertThat(clienteListado.get("telefone").asText()).isEqualTo("(11) 99876-5432");
        assertThat(clienteListado.get("email").asText()).isEqualTo("teste@bigbank.dev");
        assertThat(clienteListado.get("ativo").asBoolean()).isTrue();

        // 2. Login do cliente de teste por e-mail
        JsonNode clientePorEmail = login("teste@bigbank.dev", "Teste@BigBank2026");
        String clienteToken = clientePorEmail.get("accessToken").asText();
        String clienteId = clientePorEmail.get("usuario").get("id").asText();
        assertThat(clienteToken).isNotBlank();
        assertThat(clienteToken.split("\\.")).hasSize(3);
        assertThat(clientePorEmail.get("usuario").get("perfil").asText()).isEqualTo("CLIENTE");
        assertThat(clienteId).isEqualTo(clienteListado.get("id").asText());

        // Consulta direta do próprio perfil do cliente por ID
        JsonNode perfilCliente = getJson("/api/v1/clientes/" + clienteId, clienteToken);
        assertThat(perfilCliente.get("nome").asText()).isEqualTo("Maria Clara Teste");
        assertThat(perfilCliente.get("cpfFormatado").asText()).isEqualTo("529.982.247-25");
        assertThat(perfilCliente.get("endereco").asText()).isEqualTo("Av. Paulista, 1000 - São Paulo, SP");
        assertThat(perfilCliente.get("telefone").asText()).isEqualTo("(11) 99876-5432");
        assertThat(perfilCliente.get("email").asText()).isEqualTo("teste@bigbank.dev");
        assertThat(perfilCliente.get("ativo").asBoolean()).isTrue();

        // 3. Login do mesmo cliente por CPF
        JsonNode clientePorCpf = login("52998224725", "Teste@BigBank2026");
        assertThat(clientePorCpf.get("accessToken").asText()).isNotBlank();
        assertThat(clientePorCpf.get("usuario").get("perfil").asText()).isEqualTo("CLIENTE");
        assertThat(clientePorCpf.get("usuario").get("id").asText()).isEqualTo(clienteId);

        // 4. Contas do cliente (Conta Corrente e Conta Poupança) com saldos exatos
        JsonNode contas = getJson("/api/v1/contas/cliente/" + clienteId, clienteToken);
        assertThat(contas).hasSize(2);

        JsonNode contaCorrente = encontrarPorTipo(contas, "CONTA_CORRENTE");
        JsonNode contaPoupanca = encontrarPorTipo(contas, "CONTA_POUPANCA");

        assertThat(contaCorrente.get("saldo").decimalValue()).isEqualByComparingTo(new BigDecimal("3119.70"));
        assertThat(contaPoupanca.get("saldo").decimalValue()).isEqualByComparingTo(new BigDecimal("2000.00"));

        // 5. Extrato da Conta Corrente (6 lançamentos esperados)
        long ccNumero = contaCorrente.get("numeroConta").asLong();
        JsonNode extratoCc = getJson("/api/v1/contas/" + ccNumero + "/extrato", clienteToken).get("itens");
        assertThat(extratoCc).hasSize(6);
        assertThat(extrairTipos(extratoCc)).containsExactlyInAnyOrder(
                "DEPOSITO",
                "SAQUE",
                "TAXA_SAQUE",
                "TRANSFERENCIA_ENVIADA",
                "TAXA_MANUTENCAO",
                "PAGAMENTO_FATURA"
        );

        // 6. Extrato da Conta Poupança (2 lançamentos esperados)
        long cpNumero = contaPoupanca.get("numeroConta").asLong();
        JsonNode extratoCp = getJson("/api/v1/contas/" + cpNumero + "/extrato", clienteToken).get("itens");
        assertThat(extratoCp).hasSize(2);
        assertThat(extrairTipos(extratoCp)).containsExactlyInAnyOrder(
                "DEPOSITO",
                "TRANSFERENCIA_RECEBIDA"
        );

        // 7. Produtos bancários contratados (4 modalidades completas)
        JsonNode produtos = getJson("/api/v1/produtos/cliente/" + clienteId, clienteToken);
        assertThat(produtos).hasSize(4);

        JsonNode cartao = encontrarPorTipo(produtos, "CARTAO_CREDITO");
        assertThat(cartao.get("limiteTotal").decimalValue()).isEqualByComparingTo(new BigDecimal("8000.00"));
        assertThat(cartao.get("faturaAtual").decimalValue()).isEqualByComparingTo(new BigDecimal("520.50"));
        assertThat(cartao.get("limiteDisponivel").decimalValue()).isEqualByComparingTo(new BigDecimal("7479.50"));

        JsonNode emprestimo = encontrarPorTipo(produtos, "EMPRESTIMO");
        assertThat(emprestimo.get("valorPrincipal").decimalValue()).isEqualByComparingTo(new BigDecimal("10000.00"));
        assertThat(emprestimo.get("parcelas").asInt()).isEqualTo(24);
        assertThat(emprestimo.get("parcelasPagas").asInt()).isEqualTo(2);
        assertThat(emprestimo.get("ativo").asBoolean()).isTrue();

        JsonNode investimento = encontrarPorTipo(produtos, "INVESTIMENTO");
        assertThat(investimento.get("nomeAtivo").asText()).isEqualTo("Tesouro Selic 2029");
        assertThat(investimento.get("valorInicial").decimalValue()).isEqualByComparingTo(new BigDecimal("3500.00"));

        JsonNode seguro = encontrarPorTipo(produtos, "SEGURO");
        assertThat(seguro.get("tipoSeguro").asText()).isEqualTo("Seguro Vida e Proteção Financeira");
        assertThat(seguro.get("cobertura").decimalValue()).isEqualByComparingTo(new BigDecimal("150000.00"));
    }

    @Test
    @DisplayName("deve ser idempotente ao reexecutar o seed sem duplicar registros nem alterar saldos")
    void deveSerIdempotenteAoReexecutarSeed() {
        dadosTesteSeedRunner.executarSeed();

        assertThat(gestorRepository.existePorLogin("admin.bigbank")).isTrue();

        List<Cliente> clientes = clienteRepository.listarTodos(false);
        assertThat(clientes).hasSize(1);
        UUID clienteId = clientes.getFirst().getId();

        List<Conta> contas = contaRepository.listarPorCliente(clienteId);
        assertThat(contas).hasSize(2);
        assertThat(contaRepository.listarTodas()).hasSize(2);

        ContaCorrente contaCorrente = contas.stream()
                .filter(ContaCorrente.class::isInstance)
                .map(ContaCorrente.class::cast)
                .findFirst()
                .orElseThrow();
        ContaPoupanca contaPoupanca = contas.stream()
                .filter(ContaPoupanca.class::isInstance)
                .map(ContaPoupanca.class::cast)
                .findFirst()
                .orElseThrow();

        assertThat(contaCorrente.getSaldo().valor()).isEqualByComparingTo(new BigDecimal("3119.70"));
        assertThat(contaPoupanca.getSaldo().valor()).isEqualByComparingTo(new BigDecimal("2000.00"));

        assertThat(transacaoRepository.listarPorConta(contaCorrente.getNumeroConta(), null, null, null)).hasSize(6);
        assertThat(transacaoRepository.listarPorConta(contaPoupanca.getNumeroConta(), null, null, null)).hasSize(2);

        assertThat(produtoRepository.listarPorCliente(clienteId)).hasSize(4);
        assertThat(produtoRepository.listarTodos()).hasSize(4);
    }
}
