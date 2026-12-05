package br.com.sol.api.admin;

import br.com.sol.api.erro.ErroApi;
import br.com.sol.api.excursao.Excursao;
import br.com.sol.api.excursao.ExcursaoAdmin;
import br.com.sol.api.excursao.ExcursaoRepository;
import br.com.sol.api.publico.PublicoController;
import br.com.sol.api.seguranca.Caminhos;
import br.com.sol.api.seguranca.TokenService;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras da área da Solange: login, troca de senha, consulta e edição dos dados internos. */
@Service
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    private final UsuarioRepository usuarios;
    private final ExcursaoRepository excursoes;
    private final PasswordEncoder senhas;
    private final TokenService tokens;

    /**
     * Hash de uma senha qualquer, usado quando o usuário não existe: a verificação leva o mesmo tempo
     * nos dois casos, então o tempo de resposta não revela quais logins existem.
     */
    private final String hashFicticio;

    public AdminService(UsuarioRepository usuarios, ExcursaoRepository excursoes, PasswordEncoder senhas, TokenService tokens) {
        this.usuarios = usuarios;
        this.excursoes = excursoes;
        this.senhas = senhas;
        this.tokens = tokens;
        this.hashFicticio = senhas.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public LoginResposta login(LoginPedido p, String ip) {
        if (p == null || p.usuario() == null || p.usuario().isBlank() || p.senha() == null || p.senha().isEmpty()
                || p.usuario().length() > 40 || p.senha().length() > 200) {
            throw new ErroApi(400, "Informe usuário e senha.");
        }
        Optional<Usuario> encontrado = usuarios.findByLogin(p.usuario());
        boolean confere = senhas.matches(p.senha(), encontrado.map(Usuario::getSenhaHash).orElse(hashFicticio));
        if (encontrado.isEmpty() || !confere) {
            // Mesma resposta para usuário inexistente e senha errada: não revela quais logins existem.
            log.warn("Login recusado para '{}' a partir de {}", Caminhos.paraLog(p.usuario()), ip);
            throw new ErroApi(401, "Usuário ou senha inválidos.");
        }
        Usuario u = encontrado.get();
        if (senhas.upgradeEncoding(u.getSenhaHash())) {
            u.setSenhaHash(senhas.encode(p.senha()));   // atualiza hashes antigos para o algoritmo atual
        }
        log.info("Login de '{}' a partir de {}", u.getLogin(), ip);
        return resposta(u);
    }

    /** Troca a senha e devolve um token novo: os tokens emitidos antes deixam de valer. */
    @Transactional
    public LoginResposta trocarSenha(String login, TrocaSenhaPedido p) {
        Usuario u = usuarios.findByLogin(login).orElseThrow(() -> new ErroApi(401, "Faça login novamente."));
        if (p == null || p.senhaAtual() == null || p.senhaAtual().isEmpty() || p.novaSenha() == null || p.novaSenha().isEmpty()) {
            throw new ErroApi(400, "Informe a senha atual e a nova senha.");
        }
        if (p.senhaAtual().length() > 200 || !senhas.matches(p.senhaAtual(), u.getSenhaHash())) {
            log.warn("Troca de senha recusada para '{}': senha atual incorreta", u.getLogin());
            throw ErroApi.validacao("senhaAtual", "Senha atual incorreta.");
        }
        if (p.novaSenha().length() < 10 || p.novaSenha().length() > 200) {
            throw ErroApi.validacao("novaSenha", "A nova senha precisa ter de 10 a 200 caracteres.");
        }
        if (p.novaSenha().equals(p.senhaAtual())) {
            throw ErroApi.validacao("novaSenha", "A nova senha precisa ser diferente da atual.");
        }
        u.setSenhaHash(senhas.encode(p.novaSenha()));
        log.info("Senha de '{}' alterada; sessões anteriores encerradas", u.getLogin());
        return resposta(u);
    }

    @Transactional(readOnly = true)
    public List<ExcursaoAdmin> listar() {
        return excursoes.findAll(Sort.by("ordem")).stream().map(ExcursaoAdmin::de).toList();
    }

    @Transactional
    public ExcursaoAdmin editar(String id, JsonNode corpo, String quem) {
        PublicoController.validarId(id);
        Excursao x = excursoes.findById(id).orElseThrow(ErroApi::naoEncontrada);
        List<String> campos = EdicaoExcursao.aplicar(x, corpo);
        log.info("Excursão '{}' alterada por '{}': {}", id, quem, String.join(", ", campos));
        return ExcursaoAdmin.de(x);
    }

    private LoginResposta resposta(Usuario u) {
        TokenService.Token t = tokens.gerar(u);
        return new LoginResposta(t.valor(), t.expiraEm(), u.getLogin());
    }
}
