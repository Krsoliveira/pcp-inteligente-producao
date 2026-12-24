package com.krsoliveira.pcp.infrastructure.config;

import com.krsoliveira.pcp.application.auditoria.ConsultarTrilhaDeAuditoria;
import com.krsoliveira.pcp.application.acesso.AtribuirPerfilAoUsuario;
import com.krsoliveira.pcp.application.acesso.AtualizarPerfilAcesso;
import com.krsoliveira.pcp.application.acesso.ConsultarAcessos;
import com.krsoliveira.pcp.application.acesso.ConsultarUsuarioLogado;
import com.krsoliveira.pcp.application.acesso.CriarPerfilAcesso;
import com.krsoliveira.pcp.application.acesso.CriarUsuarioPorGestor;
import com.krsoliveira.pcp.application.acesso.ExcluirPerfilAcesso;
import com.krsoliveira.pcp.application.acesso.DesativacaoDeUsuario;
import com.krsoliveira.pcp.application.acesso.RedefinirSenhaDoUsuario;
import com.krsoliveira.pcp.application.acesso.TrocarMinhaSenha;
import com.krsoliveira.pcp.application.auth.AbrirSessao;
import com.krsoliveira.pcp.application.auth.RegistrarUsuario;
import com.krsoliveira.pcp.application.centro.CadastrarCentroDeTrabalho;
import com.krsoliveira.pcp.application.centro.ConsultarCentrosDeTrabalho;
import com.krsoliveira.pcp.application.centro.EditarCentroDeTrabalho;
import com.krsoliveira.pcp.application.centro.SituacaoDoCentroDeTrabalho;
import com.krsoliveira.pcp.application.comum.PermissoesDoUsuarioAtual;
import com.krsoliveira.pcp.application.comum.ExecucaoAuditada;
import com.krsoliveira.pcp.application.comum.Transacao;
import com.krsoliveira.pcp.application.comum.UsuarioAtual;
import com.krsoliveira.pcp.application.consumo.AdicionarConsumoMaterial;
import com.krsoliveira.pcp.application.consumo.ConsultarConsumoMaterial;
import com.krsoliveira.pcp.application.consumo.ConsultarLotesDoConsumo;
import com.krsoliveira.pcp.application.consumo.EstornarConsumoMaterial;
import com.krsoliveira.pcp.application.consumo.LancarConsumoDaOrdem;
import com.krsoliveira.pcp.application.consumo.ProjetarConsumoMaterial;
import com.krsoliveira.pcp.application.consumo.RegistrarConsumoMaterial;
import com.krsoliveira.pcp.application.fornecedor.CadastrarFornecedor;
import com.krsoliveira.pcp.application.fornecedor.ConsultarFornecedores;
import com.krsoliveira.pcp.application.fornecedor.EditarFornecedor;
import com.krsoliveira.pcp.application.fornecedor.SituacaoDoFornecedor;
import com.krsoliveira.pcp.application.lista.AtivarListaTecnica;
import com.krsoliveira.pcp.application.lista.CadastrarListaTecnica;
import com.krsoliveira.pcp.application.lista.CompararListasTecnicas;
import com.krsoliveira.pcp.application.lista.ConsultarListaTecnica;
import com.krsoliveira.pcp.application.lista.RetirarListaTecnicaDeUso;
import com.krsoliveira.pcp.application.lote.ConsultarLotes;
import com.krsoliveira.pcp.application.lote.RastrearLote;
import com.krsoliveira.pcp.application.estoque.ConsultarEstoque;
import com.krsoliveira.pcp.application.notafiscal.ConsultarNotasFiscais;
import com.krsoliveira.pcp.application.notafiscal.RegistrarEntradaNotaFiscal;
import com.krsoliveira.pcp.domain.estoque.ConsultaEstoque;
import com.krsoliveira.pcp.domain.notafiscal.NotaFiscalEntradaRepository;
import com.krsoliveira.pcp.application.material.CadastrarMaterial;
import com.krsoliveira.pcp.application.material.ConsultarMateriais;
import com.krsoliveira.pcp.application.material.DefinirEstoqueMinimo;
import com.krsoliveira.pcp.application.ordem.AtualizarStatusOrdemProducao;
import com.krsoliveira.pcp.application.ordem.AtualizarTipoOrdem;
import com.krsoliveira.pcp.application.dashboard.ConsultarAtrasosPorCentro;
import com.krsoliveira.pcp.application.layout.AlterarLayout;
import com.krsoliveira.pcp.application.layout.ConsultarLayouts;
import com.krsoliveira.pcp.application.layout.CriarLayout;
import com.krsoliveira.pcp.application.layout.DonoDosLayouts;
import com.krsoliveira.pcp.application.layout.ExcluirLayout;
import com.krsoliveira.pcp.application.relatorio.ConsultarConsumoDeOrdens;
import com.krsoliveira.pcp.application.dashboard.ConsultarEntregasPorMes;
import com.krsoliveira.pcp.application.dashboard.ConsultarResumoProducao;
import com.krsoliveira.pcp.application.ordem.CadastrarTipoOrdem;
import com.krsoliveira.pcp.application.ordem.ConcluirOrdemProducao;
import com.krsoliveira.pcp.application.ordem.ConsultarOrdensProducao;
import com.krsoliveira.pcp.application.ordem.ConsultarTiposOrdem;
import com.krsoliveira.pcp.application.ordem.CriarOrdemProducao;
import com.krsoliveira.pcp.application.ordem.EditarOrdemProducao;
import com.krsoliveira.pcp.domain.auditoria.TrilhaDeAuditoria;
import com.krsoliveira.pcp.domain.centro.CentroDeTrabalhoRepository;
import com.krsoliveira.pcp.domain.layout.LayoutDeRelatorioRepository;
import com.krsoliveira.pcp.domain.consumo.ConsumoMaterialRepository;
import com.krsoliveira.pcp.domain.acesso.PerfilAcessoRepository;
import com.krsoliveira.pcp.domain.lista.ListaTecnicaRepository;
import com.krsoliveira.pcp.domain.lote.AlocacaoLoteRepository;
import com.krsoliveira.pcp.domain.fornecedor.FornecedorRepository;
import com.krsoliveira.pcp.domain.lote.LoteRepository;
import com.krsoliveira.pcp.domain.material.MaterialRepository;
import com.krsoliveira.pcp.domain.ordem.OrdemProducaoRepository;
import com.krsoliveira.pcp.domain.ordem.SequenciaDeCodigoDaOrdem;
import com.krsoliveira.pcp.domain.ordem.TipoOrdemRepository;
import com.krsoliveira.pcp.domain.usuario.CodificadorDeSenha;
import com.krsoliveira.pcp.domain.usuario.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Clock;

/**
 * Registra os casos de uso como beans do Spring.
 *
 * Este é o ÚNICO lugar onde aplicação e infraestrutura se encontram:
 * as classes de caso de uso permanecem livres de anotações de framework,
 * e a "cola" fica isolada aqui.
 */
@Configuration
public class ConfiguracaoCasosDeUso {

    // --- Auditoria ---

    @Bean
    ExecucaoAuditada execucaoAuditada(UsuarioAtual usuarioAtual, Transacao transacao,
                                      TrilhaDeAuditoria trilha) {
        return new ExecucaoAuditada(usuarioAtual, transacao, trilha);
    }

    @Bean
    ConsultarTrilhaDeAuditoria consultarTrilhaDeAuditoria(TrilhaDeAuditoria trilha) {
        return new ConsultarTrilhaDeAuditoria(trilha);
    }

    // --- Consumo de Material ---

    @Bean
    ProjetarConsumoMaterial projetarConsumoMaterial(ConsumoMaterialRepository consumoRepository,
                                                     ListaTecnicaRepository listaTecnicaRepository) {
        return new ProjetarConsumoMaterial(consumoRepository, listaTecnicaRepository);
    }

    @Bean
    RegistrarConsumoMaterial registrarConsumoMaterial(ConsumoMaterialRepository consumoRepository,
                                                      OrdemProducaoRepository ordemRepository,
                                                      MaterialRepository materialRepository,
                                                      LoteRepository loteRepository,
                                                      AlocacaoLoteRepository alocacaoRepository,
                                                      ExecucaoAuditada execucao,
                                                      Clock relogio) {
        return new RegistrarConsumoMaterial(consumoRepository, ordemRepository, materialRepository,
                loteRepository, alocacaoRepository, execucao, relogio);
    }

    @Bean
    EstornarConsumoMaterial estornarConsumoMaterial(ConsumoMaterialRepository consumoRepository,
                                                    OrdemProducaoRepository ordemRepository,
                                                    MaterialRepository materialRepository,
                                                    LoteRepository loteRepository,
                                                    AlocacaoLoteRepository alocacaoRepository,
                                                    ExecucaoAuditada execucao) {
        return new EstornarConsumoMaterial(consumoRepository, ordemRepository, materialRepository,
                loteRepository, alocacaoRepository, execucao);
    }

    @Bean
    AdicionarConsumoMaterial adicionarConsumoMaterial(OrdemProducaoRepository ordemRepository,
                                                      MaterialRepository materialRepository,
                                                      ConsumoMaterialRepository consumoRepository,
                                                      TipoOrdemRepository tipoOrdemRepository,
                                                      RegistrarConsumoMaterial registrarConsumoMaterial,
                                                      ExecucaoAuditada execucao) {
        return new AdicionarConsumoMaterial(ordemRepository, materialRepository, consumoRepository, tipoOrdemRepository,
                registrarConsumoMaterial, execucao);
    }

    @Bean
    LancarConsumoDaOrdem lancarConsumoDaOrdem(OrdemProducaoRepository ordemRepository,
                                              ConsumoMaterialRepository consumoRepository,
                                              MaterialRepository materialRepository,
                                              RegistrarConsumoMaterial registrarConsumoMaterial,
                                              AdicionarConsumoMaterial adicionarConsumoMaterial,
                                              ExecucaoAuditada execucao) {
        return new LancarConsumoDaOrdem(ordemRepository, consumoRepository, materialRepository,
                registrarConsumoMaterial, adicionarConsumoMaterial, execucao);
    }

    @Bean
    ConsultarLotesDoConsumo consultarLotesDoConsumo(ConsumoMaterialRepository consumoRepository,
                                                    AlocacaoLoteRepository alocacaoRepository,
                                                    LoteRepository loteRepository) {
        return new ConsultarLotesDoConsumo(consumoRepository, alocacaoRepository, loteRepository);
    }

    @Bean
    ConsultarConsumoMaterial consultarConsumoMaterial(ConsumoMaterialRepository consumoRepository) {
        return new ConsultarConsumoMaterial(consumoRepository);
    }

    // --- Lotes ---

    @Bean
    ConsultarLotes consultarLotes(LoteRepository loteRepository) {
        return new ConsultarLotes(loteRepository);
    }

    @Bean
    RastrearLote rastrearLote(LoteRepository loteRepository, AlocacaoLoteRepository alocacaoRepository,
                              ConsumoMaterialRepository consumoRepository,
                              OrdemProducaoRepository ordemRepository) {
        return new RastrearLote(loteRepository, alocacaoRepository, consumoRepository, ordemRepository);
    }

    // --- Suprimentos: notas fiscais de entrada e estoque (ADR-0012) ---

    @Bean
    RegistrarEntradaNotaFiscal registrarEntradaNotaFiscal(NotaFiscalEntradaRepository notaRepository,
                                                          LoteRepository loteRepository,
                                                          MaterialRepository materialRepository,
                                                          FornecedorRepository fornecedorRepository,
                                                          ExecucaoAuditada execucao) {
        return new RegistrarEntradaNotaFiscal(notaRepository, loteRepository, materialRepository,
                fornecedorRepository, execucao);
    }

    @Bean
    ConsultarNotasFiscais consultarNotasFiscais(NotaFiscalEntradaRepository notaRepository,
                                                LoteRepository loteRepository) {
        return new ConsultarNotasFiscais(notaRepository, loteRepository);
    }

    @Bean
    ConsultarEstoque consultarEstoque(ConsultaEstoque consultaEstoque, MaterialRepository materialRepository) {
        return new ConsultarEstoque(consultaEstoque, materialRepository);
    }

    // --- Ordens de produção ---

    @Bean
    CriarOrdemProducao criarOrdemProducao(OrdemProducaoRepository ordemRepository,
                                          ProjetarConsumoMaterial projetarConsumoMaterial,
                                          MaterialRepository materialRepository,
                                          ListaTecnicaRepository listaTecnicaRepository,
                                          TipoOrdemRepository tipoOrdemRepository,
                                          CentroDeTrabalhoRepository centroRepository,
                                          SequenciaDeCodigoDaOrdem sequencia,
                                          ExecucaoAuditada execucao) {
        return new CriarOrdemProducao(ordemRepository, projetarConsumoMaterial, materialRepository,
                listaTecnicaRepository, tipoOrdemRepository, centroRepository, sequencia, execucao);
    }

    @Bean
    EditarOrdemProducao editarOrdemProducao(OrdemProducaoRepository ordemRepository,
                                            ConsumoMaterialRepository consumoRepository,
                                            ProjetarConsumoMaterial projetarConsumoMaterial,
                                            MaterialRepository materialRepository,
                                            ListaTecnicaRepository listaTecnicaRepository,
                                            TipoOrdemRepository tipoOrdemRepository,
                                            CentroDeTrabalhoRepository centroRepository,
                                            ExecucaoAuditada execucao) {
        return new EditarOrdemProducao(ordemRepository, consumoRepository, projetarConsumoMaterial,
                materialRepository, listaTecnicaRepository, tipoOrdemRepository, centroRepository,
                execucao);
    }

    @Bean
    ConsultarOrdensProducao consultarOrdensProducao(OrdemProducaoRepository repositorio) {
        return new ConsultarOrdensProducao(repositorio);
    }

    @Bean
    ConsultarResumoProducao consultarResumoProducao(OrdemProducaoRepository ordens, LoteRepository lotes) {
        return new ConsultarResumoProducao(ordens, lotes);
    }

    @Bean
    ConsultarConsumoDeOrdens consultarConsumoDeOrdens(OrdemProducaoRepository ordens, ConsumoMaterialRepository consumos,
                                                      MaterialRepository materiais) {
        return new ConsultarConsumoDeOrdens(ordens, consumos, materiais);
    }

    @Bean
    ConsultarEntregasPorMes consultarEntregasPorMes(OrdemProducaoRepository ordens) {
        return new ConsultarEntregasPorMes(ordens);
    }

    @Bean
    ConsultarAtrasosPorCentro consultarAtrasosPorCentro(OrdemProducaoRepository ordens) {
        return new ConsultarAtrasosPorCentro(ordens);
    }

    @Bean
    AtualizarStatusOrdemProducao atualizarStatusOrdemProducao(OrdemProducaoRepository repositorio,
                                                              ExecucaoAuditada execucao) {
        return new AtualizarStatusOrdemProducao(repositorio, execucao);
    }

    @Bean
    ConcluirOrdemProducao concluirOrdemProducao(OrdemProducaoRepository ordemRepository,
                                                 ConsumoMaterialRepository consumoRepository,
                                                 LoteRepository loteRepository,
                                                 MaterialRepository materialRepository,
                                                 ExecucaoAuditada execucao) {
        return new ConcluirOrdemProducao(ordemRepository, consumoRepository,
                loteRepository, materialRepository, execucao);
    }

    // --- Tipos de ordem ---

    @Bean
    CadastrarTipoOrdem cadastrarTipoOrdem(TipoOrdemRepository tipoOrdemRepository,
                                          ExecucaoAuditada execucao) {
        return new CadastrarTipoOrdem(tipoOrdemRepository, execucao);
    }

    @Bean
    ConsultarTiposOrdem consultarTiposOrdem(TipoOrdemRepository tipoOrdemRepository) {
        return new ConsultarTiposOrdem(tipoOrdemRepository);
    }

    @Bean
    AtualizarTipoOrdem atualizarTipoOrdem(TipoOrdemRepository tipoOrdemRepository,
                                          ExecucaoAuditada execucao) {
        return new AtualizarTipoOrdem(tipoOrdemRepository, execucao);
    }

    // --- Fornecedores ---

    @Bean
    CadastrarFornecedor cadastrarFornecedor(FornecedorRepository fornecedores, ExecucaoAuditada execucao) {
        return new CadastrarFornecedor(fornecedores, execucao);
    }

    @Bean
    ConsultarFornecedores consultarFornecedores(FornecedorRepository fornecedores) {
        return new ConsultarFornecedores(fornecedores);
    }

    @Bean
    EditarFornecedor editarFornecedor(FornecedorRepository fornecedores, ExecucaoAuditada execucao) {
        return new EditarFornecedor(fornecedores, execucao);
    }

    @Bean
    SituacaoDoFornecedor situacaoDoFornecedor(FornecedorRepository fornecedores, ExecucaoAuditada execucao) {
        return new SituacaoDoFornecedor(fornecedores, execucao);
    }

    // --- Centros de trabalho ---

    @Bean
    CadastrarCentroDeTrabalho cadastrarCentroDeTrabalho(CentroDeTrabalhoRepository centros, ExecucaoAuditada execucao) {
        return new CadastrarCentroDeTrabalho(centros, execucao);
    }

    @Bean
    ConsultarCentrosDeTrabalho consultarCentrosDeTrabalho(CentroDeTrabalhoRepository centros) {
        return new ConsultarCentrosDeTrabalho(centros);
    }

    @Bean
    EditarCentroDeTrabalho editarCentroDeTrabalho(CentroDeTrabalhoRepository centros, ExecucaoAuditada execucao) {
        return new EditarCentroDeTrabalho(centros, execucao);
    }

    @Bean
    SituacaoDoCentroDeTrabalho situacaoDoCentroDeTrabalho(CentroDeTrabalhoRepository centros, ExecucaoAuditada execucao) {
        return new SituacaoDoCentroDeTrabalho(centros, execucao);
    }

    // --- Layouts de relatório ---

    @Bean
    DonoDosLayouts donoDosLayouts(UsuarioAtual usuarioAtual, UsuarioRepository usuarios, PermissoesDoUsuarioAtual permissoes) {
        return new DonoDosLayouts(usuarioAtual, usuarios, permissoes);
    }

    @Bean
    ConsultarLayouts consultarLayouts(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono) {
        return new ConsultarLayouts(layouts, dono);
    }

    @Bean
    CriarLayout criarLayout(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono, Transacao transacao) {
        return new CriarLayout(layouts, dono, transacao);
    }

    @Bean
    AlterarLayout alterarLayout(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono, Transacao transacao) {
        return new AlterarLayout(layouts, dono, transacao);
    }

    @Bean
    ExcluirLayout excluirLayout(LayoutDeRelatorioRepository layouts, DonoDosLayouts dono, Transacao transacao) {
        return new ExcluirLayout(layouts, dono, transacao);
    }

    // --- Materiais ---

    @Bean
    CadastrarMaterial cadastrarMaterial(MaterialRepository materialRepository, ExecucaoAuditada execucao) {
        return new CadastrarMaterial(materialRepository, execucao);
    }

    @Bean
    DefinirEstoqueMinimo definirEstoqueMinimo(MaterialRepository materialRepository, ExecucaoAuditada execucao) {
        return new DefinirEstoqueMinimo(materialRepository, execucao);
    }

    @Bean
    ConsultarMateriais consultarMateriais(MaterialRepository materialRepository) {
        return new ConsultarMateriais(materialRepository);
    }

    // --- Listas técnicas ---

    @Bean
    CadastrarListaTecnica cadastrarListaTecnica(ListaTecnicaRepository listaTecnicaRepository,
                                                MaterialRepository materialRepository,
                                                ConsultarListaTecnica consultarListaTecnica,
                                                ExecucaoAuditada execucao) {
        return new CadastrarListaTecnica(listaTecnicaRepository, materialRepository, consultarListaTecnica, execucao);
    }

    @Bean
    AtivarListaTecnica ativarListaTecnica(ListaTecnicaRepository listaTecnicaRepository,
                                          MaterialRepository materialRepository,
                                          ExecucaoAuditada execucao) {
        return new AtivarListaTecnica(listaTecnicaRepository, materialRepository, execucao);
    }

    @Bean
    RetirarListaTecnicaDeUso retirarListaTecnicaDeUso(ListaTecnicaRepository listaTecnicaRepository,
                                                      MaterialRepository materialRepository,
                                                      ExecucaoAuditada execucao) {
        return new RetirarListaTecnicaDeUso(listaTecnicaRepository, materialRepository, execucao);
    }

    @Bean
    CompararListasTecnicas compararListasTecnicas(ListaTecnicaRepository listaTecnicaRepository,
                                                  PermissoesDoUsuarioAtual permissoesAtuais) {
        return new CompararListasTecnicas(listaTecnicaRepository, permissoesAtuais);
    }

    @Bean
    ConsultarListaTecnica consultarListaTecnica(ListaTecnicaRepository listaTecnicaRepository,
                                                PermissoesDoUsuarioAtual permissoesAtuais) {
        return new ConsultarListaTecnica(listaTecnicaRepository, permissoesAtuais);
    }

    // --- Controle de acesso (ADR-0020) ---

    @Bean
    CriarPerfilAcesso criarPerfilAcesso(PerfilAcessoRepository perfilRepository,
                                        PermissoesDoUsuarioAtual permissoesAtuais, ExecucaoAuditada execucao) {
        return new CriarPerfilAcesso(perfilRepository, permissoesAtuais, execucao);
    }

    @Bean
    AtualizarPerfilAcesso atualizarPerfilAcesso(PerfilAcessoRepository perfilRepository,
                                                PermissoesDoUsuarioAtual permissoesAtuais, ExecucaoAuditada execucao) {
        return new AtualizarPerfilAcesso(perfilRepository, permissoesAtuais, execucao);
    }

    @Bean
    ExcluirPerfilAcesso excluirPerfilAcesso(PerfilAcessoRepository perfilRepository, UsuarioRepository usuarioRepository,
                                            PermissoesDoUsuarioAtual permissoesAtuais, ExecucaoAuditada execucao) {
        return new ExcluirPerfilAcesso(perfilRepository, usuarioRepository, permissoesAtuais, execucao);
    }

    @Bean
    CriarUsuarioPorGestor criarUsuarioPorGestor(PerfilAcessoRepository perfilRepository, RegistrarUsuario registrarUsuario,
                                                PermissoesDoUsuarioAtual permissoesAtuais, UsuarioAtual usuarioAtual) {
        return new CriarUsuarioPorGestor(perfilRepository, registrarUsuario, permissoesAtuais, usuarioAtual);
    }

    @Bean
    AtribuirPerfilAoUsuario atribuirPerfilAoUsuario(UsuarioRepository usuarioRepository, PerfilAcessoRepository perfilRepository,
                                                    PermissoesDoUsuarioAtual permissoesAtuais, ExecucaoAuditada execucao) {
        return new AtribuirPerfilAoUsuario(usuarioRepository, perfilRepository, permissoesAtuais, execucao);
    }

    @Bean
    TrocarMinhaSenha trocarMinhaSenha(UsuarioRepository usuarioRepository, CodificadorDeSenha codificadorDeSenha,
                                      ExecucaoAuditada execucao) {
        return new TrocarMinhaSenha(usuarioRepository, codificadorDeSenha, execucao);
    }

    @Bean
    RedefinirSenhaDoUsuario redefinirSenhaDoUsuario(UsuarioRepository usuarioRepository, PerfilAcessoRepository perfilRepository,
                                                    CodificadorDeSenha codificadorDeSenha,
                                                    PermissoesDoUsuarioAtual permissoesAtuais, ExecucaoAuditada execucao) {
        return new RedefinirSenhaDoUsuario(usuarioRepository, perfilRepository, codificadorDeSenha, permissoesAtuais, execucao);
    }

    @Bean
    DesativacaoDeUsuario desativacaoDeUsuario(UsuarioRepository usuarioRepository, PerfilAcessoRepository perfilRepository,
                                              PermissoesDoUsuarioAtual permissoesAtuais, ExecucaoAuditada execucao) {
        return new DesativacaoDeUsuario(usuarioRepository, perfilRepository, permissoesAtuais, execucao);
    }

    @Bean
    ConsultarAcessos consultarAcessos(PerfilAcessoRepository perfilRepository, UsuarioRepository usuarioRepository) {
        return new ConsultarAcessos(perfilRepository, usuarioRepository);
    }

    @Bean
    ConsultarUsuarioLogado consultarUsuarioLogado(UsuarioAtual usuarioAtual, UsuarioRepository usuarioRepository,
                                                  PerfilAcessoRepository perfilRepository) {
        return new ConsultarUsuarioLogado(usuarioAtual, usuarioRepository, perfilRepository);
    }

    // --- Autenticação ---

    @Bean
    RegistrarUsuario registrarUsuario(UsuarioRepository usuarioRepository,
                                      PerfilAcessoRepository perfilRepository,
                                      CodificadorDeSenha codificadorDeSenha,
                                      ExecucaoAuditada execucao,
                                      @Value("${pcp.seguranca.autocadastro-habilitado:true}") boolean autocadastroHabilitado) {
        return new RegistrarUsuario(usuarioRepository, perfilRepository, codificadorDeSenha, execucao, autocadastroHabilitado);
    }

    @Bean
    AbrirSessao abrirSessao(UsuarioRepository usuarioRepository) {
        return new AbrirSessao(usuarioRepository);
    }
}
