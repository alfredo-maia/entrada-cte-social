package br.com.social.entradacte.services;

import br.com.sankhya.jape.EntityFacade;
import br.com.sankhya.jape.core.JapeSession;
import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.modelcore.MGEModelException;
import br.com.sankhya.modelcore.util.EntityFacadeFactory;
import br.com.sankhya.modelcore.util.SWRepositoryUtils;
import br.com.sankhya.jape.dao.JdbcWrapper;
import br.com.sankhya.studio.annotations.Service;
import br.com.sankhya.studio.annotations.enums.EJBTransactionType;
import br.com.sankhya.studio.annotations.hooks.TransactionType;
import javax.ejb.TransactionAttribute;
import javax.ejb.TransactionAttributeType;
import br.com.sankhya.ws.ServiceContext;
import br.com.social.entradacte.helpers.EntradasCTeHelper;
import br.com.social.entradacte.helpers.JapeHelper;
import br.com.social.entradacte.log.RegistrarLog;
import com.sankhya.util.XMLUtils;
import org.apache.commons.io.FileUtils;
import org.jdom.Element;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;

@Service(serviceName = "EntradasCTeSP")
public class EntradasCTeController {

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void ocorrenciasDeTransporte(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithoutTX(() ->
         helper.ocorrenciasDeTransporte(ctx)
        );

    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void lerChaveCTe(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithTX(() ->
            helper.lerChaveCTe(ctx)
        );

    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void finalizarLeituraChaveCTe(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithTX(() ->
            helper.finalizarLeituraChaveCTe(ctx)
        );

    }

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void downloadXML(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithoutTX(() ->
            helper.downloadXML(ctx)
        );

    }

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void visualizarDadosXML(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithoutTX(() ->
            helper.visualizarDadosXML(ctx)
        );

    }

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void processarCTes(ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithoutTX(() ->
            helper.processarCTes(ctx)
        );
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void visualizarAnexo(final ServiceContext ctx) throws Exception {
        // Mantendo a lógica específica aqui, pois envolve busca de arquivo antes de
        // chamar o helper
        JapeSession.SessionHandle hnd = null;

        try {
            hnd = JapeSession.open();
            final EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
            final Element paramsElem = XMLUtils.getRequiredChild(ctx.getRequestBody(), "params");
            final BigDecimal nuAttach = XMLUtils.getAttributeAsBigDecimal(paramsElem, "nuAttach");
            final DynamicVO anexoSistemaVO = (DynamicVO) dwfEntityFacade.findEntityByPrimaryKeyAsVO("AnexoSistema",
                    nuAttach);

            if (anexoSistemaVO == null) {
                throw new MGEModelException("Anexo não encontrado: " + nuAttach);
            }

            final File arquivo = new File(SWRepositoryUtils.getBaseFolder() + "/Sistema/Anexos/ImportacaoXMLNotas",
                    anexoSistemaVO.asString("CHAVEARQUIVO"));

            if (!arquivo.exists()) {
                // Tenta criar apenas se for necessário para operações futuras,
                // mas para visualização, se não existe, deveria ser erro ou tratado
                // diferentemente.
                // Mantendo comportamento original de criar diretório se arquivo não existe (o
                // que parece estranho, mas preservando lógica original)
                arquivo.getParentFile().mkdirs();
            }

            final EntradasCTeHelper helper = new EntradasCTeHelper();
            helper.makeChaveAcessoSession(ctx, arquivo.getName(), FileUtils.readFileToByteArray(arquivo),
                    anexoSistemaVO.asString("NOMEARQUIVO"));
        } catch (Exception e) {
            RegistrarLog.gravar_erro(e);
            throw new MGEModelException("Erro ao visualizar anexo: " + e.getMessage(), e);

        } finally {
            JapeSession.close(hnd);
        }
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void desfazerCteLido(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithTX(() ->
            helper.desfazerCteLido(ctx)
        );
    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void removerFatura(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithTX(() ->
            helper.removerFatura(ctx)
         );

    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void executeRollbackCTesProcessados(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        JapeHelper.executeWithTX(() ->
            helper.executeRollbackCTesProcessados(ctx)
        );

    }

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public void validarExclusaoNFRecebidas(final ServiceContext ctx) throws Exception {

        EntradasCTeHelper helper = new EntradasCTeHelper();
        helper.validarExclusaoNFRecebidas(ctx);

    }
}
