package br.com.sol.api.publico;

import br.com.sol.api.erro.ErroApi;
import br.com.sol.api.erro.Erros;
import br.com.sol.api.excursao.Excursao;
import br.com.sol.api.excursao.ExcursaoPublica;
import br.com.sol.api.excursao.ExcursaoRepository;
import br.com.sol.api.excursao.FiltrosExcursao;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Consultas abertas ao público: listar, ver detalhes e simular orçamento. */
@RestController
@RequestMapping("/api")
public class PublicoController {

    public static final List<String> TIPOS = List.of("bate-e-volta", "fim-de-semana", "internacional");
    public static final Pattern ID_VALIDO = Pattern.compile("^[a-z0-9-]{1,40}$");

    private final ExcursaoRepository excursoes;

    public PublicoController(ExcursaoRepository excursoes) {
        this.excursoes = excursoes;
    }

    /** GET /api/excursoes?tipo=internacional&amp;busca=madrid */
    @GetMapping("/excursoes")
    public List<ExcursaoPublica> listar(@RequestParam(required = false) String tipo,
                                        @RequestParam(required = false) String busca) {
        Erros erros = new Erros();
        if (tipo != null && !TIPOS.contains(tipo)) erros.add("tipo", "Use um destes valores: " + String.join(", ", TIPOS) + ".");
        if (busca != null && busca.length() > 60) erros.add("busca", "A busca aceita no máximo 60 caracteres.");
        erros.lancarSeHouver();

        Specification<Excursao> filtro = FiltrosExcursao.ativas();
        if (tipo != null) filtro = filtro.and(FiltrosExcursao.doTipo(tipo));
        if (busca != null && !busca.isBlank()) filtro = filtro.and(FiltrosExcursao.comTexto(busca));
        return excursoes.findAll(filtro, Sort.by("ordem")).stream().map(ExcursaoPublica::de).toList();
    }

    /** GET /api/excursoes/warner */
    @GetMapping("/excursoes/{id}")
    public ExcursaoPublica ver(@PathVariable String id) {
        validarId(id);
        return excursoes.findByIdAndAtivaTrue(id).map(ExcursaoPublica::de).orElseThrow(ErroApi::naoEncontrada);
    }

    /** POST /api/orcamento  { excursaoId, adultos, criancas, embarque } */
    @PostMapping("/orcamento")
    public OrcamentoResposta orcar(@RequestBody(required = false) OrcamentoPedido p) {
        if (p == null) throw new ErroApi(400, "Envie o pedido de orçamento em JSON.");
        int adultos = p.adultos() == null ? 0 : p.adultos();
        int criancas = p.criancas() == null ? 0 : p.criancas();

        Erros erros = new Erros();
        if (p.excursaoId() == null || !ID_VALIDO.matcher(p.excursaoId()).matches()) erros.add("excursaoId", "Código de excursão inválido.");
        if (adultos < 1 || adultos > 60) erros.add("adultos", "Informe de 1 a 60 adultos.");
        if (criancas < 0 || criancas > 60) erros.add("criancas", "Informe de 0 a 60 crianças.");
        erros.lancarSeHouver();

        Excursao x = excursoes.findByIdAndAtivaTrue(p.excursaoId()).orElseThrow(ErroApi::naoEncontrada);
        return Orcamento.calcular(x, adultos, criancas, p.embarque());
    }

    public static void validarId(String id) {
        if (!ID_VALIDO.matcher(id).matches()) throw ErroApi.validacao("id", "Código de excursão inválido.");
    }
}
