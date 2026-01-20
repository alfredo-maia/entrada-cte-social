package br.com.social.entradacte.helpers;

import br.com.sankhya.jape.EntityFacade;
import br.com.sankhya.modelcore.MGEModelException;
import br.com.sankhya.modelcore.util.EntityFacadeFactory;
import br.com.sankhya.modelcore.util.SASUtil;
import br.com.social.entradacte.dto.Empresa;

import java.math.BigDecimal;
import java.util.Map;

import br.com.sankhya.jape.bmp.PersistentLocalEntity;
import br.com.sankhya.jape.core.JapeSession;
import br.com.sankhya.jape.dao.JdbcWrapper;
import br.com.sankhya.jape.sql.NativeSql;
import br.com.sankhya.jape.util.FinderWrapper;
import br.com.sankhya.jape.util.JapeSessionContext;
import br.com.sankhya.jape.util.TXManagerUtil;

import javax.transaction.Transaction;

import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.jape.vo.EntityVO;
import br.com.sankhya.jape.vo.PrePersistEntityState;
import br.com.sankhya.modelcore.auth.AuthenticationInfo;
import br.com.sankhya.modelcore.comercial.BarramentoRegra;
import br.com.sankhya.modelcore.comercial.CTeXMLUtils;
import br.com.sankhya.modelcore.comercial.ComercialUtils;
import br.com.sankhya.modelcore.comercial.ConfirmacaoNotaHelper;
import br.com.sankhya.modelcore.comercial.ImportacaoXMLNotasUtils;
import br.com.sankhya.modelcore.comercial.centrais.CACHelper;
import br.com.sankhya.modelcore.comercial.dfe.EventoDFeCTe;
import br.com.sankhya.modelcore.comercial.nfe.ConstantsCTe;
import br.com.sankhya.modelcore.comercial.nfe.Estado;
import br.com.sankhya.modelcore.comercial.nfe.MDeUtils;
import br.com.sankhya.modelcore.facades.ImportacaoXMLNotasSPBean;
import br.com.sankhya.modelcore.helper.ConfiguracaoRecursoHelper;
import br.com.sankhya.modelcore.metadata.DataDictionaryUtils;
import br.com.sankhya.modelcore.metadata.FieldOption;
import br.com.sankhya.modelcore.util.MGECoreParameter;
import br.com.sankhya.modulemgr.MGESession;
import br.com.sankhya.nfe.NFeServiceReturn;
import br.com.sankhya.nfe.SanNFe;
import br.com.sankhya.nfe.util.Constants;
import br.com.sankhya.util.troubleshooting.SKError;
import br.com.sankhya.util.troubleshooting.TSLevel;
import br.com.sankhya.ws.ServiceCanceledException;
import br.com.sankhya.ws.ServiceContext;
import br.com.social.entradacte.log.RegistrarLog;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sankhya.util.Base64Impl;
import com.sankhya.util.BigDecimalUtil;
import com.sankhya.util.JsonUtils;
import com.sankhya.util.SessionFile;
import com.sankhya.util.StringUtils;
import com.sankhya.util.TimeUtils;
import com.sankhya.util.UIDGenerator;
import com.sankhya.util.XMLUtils;
import com.sankhya.util.ZipUtils;

import java.io.ByteArrayInputStream;
import java.io.CharArrayReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.zip.GZIPInputStream;
import javax.ejb.FinderException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

import org.jdom.Content;
import org.jdom.Document;
import org.jdom.Element;
import org.jdom.Namespace;
import org.jdom.input.SAXBuilder;
import org.xml.sax.InputSource;
import br.com.sankhya.modelcore.comercial.dfe.EventoDFe;
import br.com.sankhya.modelcore.facades.importacaoxml.PreferenciasImportacaoBean;

public class EntradasCTeHelper {

    public static final String SITUACAO_NFE_AUTORIZADO = "1";
    public static final String SITUACAO_NFE_DENEGADO = "2";
    public static final String SITUACAO_NFE_CANCELADA = "3";
    public static final String RESOURCE_ID_PORTAL_IMPORTACAO_XML_CONFIG = "br.com.sankhya.cac.ImportacaoXMLNota.config";
    private EntityFacade dwfEntityFacade;
    private int telaOrigem;
    private Empresa empresa;
    private boolean temLicencaPortalImpXml;
    private boolean prefImpCteParaEmpNaoTomadora;
    private Map<String, String> param;
    private BigDecimal codTipOperCTeTerceiro;
    private String chaveAcesso;
    private double vlrTotTabelaCteLanc;

    public EntradasCTeHelper(final int telaOrigem) throws Exception {
        this.temLicencaPortalImpXml = true;
        this.telaOrigem = telaOrigem;
        this.build();
    }

    public EntradasCTeHelper() throws Exception {
        this.temLicencaPortalImpXml = true;
        this.build();
    }

    private void build() throws Exception {

        this.dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        this.temLicencaPortalImpXml = SASUtil
                .temOpcional(new String[] { SASUtil.PORTAL_IMPORTACAO_XML_W, SASUtil.JIVAW_MDE });
        this.prefImpCteParaEmpNaoTomadora = this.getPreferenciasDFe("impCteParaEmpNaoTomadora");
        this.resolveConfiguracaoPortalImportacaoXML();
    }

    public void lerChaveCTe(final ServiceContext ctx) throws Exception {

            final EntityFacade ewf = EntityFacadeFactory.getDWFFacade();
            final JsonObject requestBody = ctx.getJsonRequestBody();
            final JsonObject paramsObj = JsonUtils.getJsonObject(requestBody, "params");
            final String chaveAcesso = JsonUtils.getString(paramsObj, "chaveAcesso");
            final String optFreteCombinado = JsonUtils.getString(paramsObj, "optFreteCombinado");
            final BigDecimal codFornGrid = JsonUtils.getBigDecimal(paramsObj, "codForn");
            final BigDecimal codUsuLogado = AuthenticationInfo.getCurrent().getUserID();
            final Element preferenciasCTeElem = this.buildPreferenciaCTe(BigDecimal.ZERO);
            final boolean aceitaEntradaCteNFeNaoEncontrada = XMLUtils.getContentChildAsBoolean(preferenciasCTeElem, "aceitaEntradaCTeComNFeNaoEncontrada");
            BigDecimal vlrToleranciaDiffFreteCalc = XMLUtils.getContentChildAsBigDecimal(preferenciasCTeElem,"vlrToleranciaDiffFreteCalc");
            if (vlrToleranciaDiffFreteCalc == null) {
                vlrToleranciaDiffFreteCalc = BigDecimal.ZERO;
            }
            final boolean retNFes = JsonUtils.getBoolean(paramsObj, "retNFes");
            final boolean retFreteCombinado = JsonUtils.getBoolean(paramsObj, "retFreteCombinado");
            double vlrTotTabelaCteLanc = 0.0;

            if (retFreteCombinado) {
                final JsonArray fretes = paramsObj.getAsJsonArray("objFrete");
                for (int i = 0; i < fretes.size(); ++i) {
                    final JsonElement fretesJsonElem = fretes.get(i);
                    final JsonObject objFreteObj = fretesJsonElem.getAsJsonObject();
                    vlrTotTabelaCteLanc = objFreteObj.get("vlrTotTabelaCteLanc").getAsJsonObject().get("$").getAsDouble();
                }
            }

            final Collection<DynamicVO> portalImportacao = (Collection<DynamicVO>) ewf
                    .findByDynamicFinderAsVO(new FinderWrapper("ImportacaoXMLNotas",
                            "this.CHAVEACESSO = ? AND this.TIPO = 'C'", new Object[] { chaveAcesso }));
            if (portalImportacao == null || portalImportacao.size() == 0) {
                final String appLink = "</br><a title=\"Abrir Portal de Importa\u00e7\u00e3o XML\" href=\"/mge/system.jsp#app/{0}/\" target=\"_top\"><u><b>Clique aqui para abrir o Portal de Importa\u00e7\u00e3o XML</b></u></a>";
                final String url = appLink.replace("{0}",
                        Base64Impl.encode("br.com.sankhya.cac.ImportacaoXMLNota".getBytes()).trim());
                final StringBuffer msg = new StringBuffer();
                msg.append(
                        "O CTe lido n\u00e3o possui arquivo na base de dados e somente poder\u00e1 ser inclu\u00eddo na leitura ap\u00f3s ser baixado no portal de importa\u00e7\u00e3o xml.");
                msg.append(url);
                throw new Exception(msg.toString());
            }
            final Collection<DynamicVO> cabecalhoNotaCTe = (Collection<DynamicVO>) ewf.findByDynamicFinderAsVO(
                    new FinderWrapper("CabecalhoNota", "this.CHAVECTE = ?", new Object[] { chaveAcesso }));
            if (cabecalhoNotaCTe != null && cabecalhoNotaCTe.size() > 0) {
                final BigDecimal nroUnico = cabecalhoNotaCTe.iterator().next().asBigDecimal("NUNOTA");
                final String pk = "{\"NUNOTA\":\"{0}\"}".replace("{0}", nroUnico.toString());
                final String appLink2 = "</br><a title=\"Abrir o CTe\" href=\"/mge/system.jsp#app/{0}/{1}/\" target=\"_top\"><u><b>Clique aqui para abrir o CTe</b></u></a>";
                String url2 = appLink2.replace("{0}",
                        Base64Impl.encode("br.com.sankhya.com.mov.CentralNotas".getBytes()).trim());
                url2 = url2.replace("{1}", Base64Impl.encode(pk.getBytes()).trim());
                final StringBuffer msg2 = new StringBuffer();
                msg2.append(String.format("A chave lida %s, j\u00e1 foi dada entrada, Nro.\u00danico %s", chaveAcesso,
                        nroUnico.toString()));
                msg2.append(url2);
                throw new Exception(msg2.toString());
            }
            final DynamicVO portalImportacaoVO = portalImportacao.iterator().next();
            if (portalImportacaoVO.asBigDecimal("AD_CODUSURECEB") != null
                    && portalImportacaoVO.asTimestamp("AD_DHUSURECEB") != null) {
                final DynamicVO usuRecebimentoVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Usuario",
                        new Object[] { portalImportacaoVO.asBigDecimal("AD_CODUSURECEB") });
                throw new Exception(String.format("CTe j\u00e1 deu entrada\nUsu\u00e1rio: %s-%s\nData/Hora: %s",
                        usuRecebimentoVO.asBigDecimal("CODUSU").toString(), usuRecebimentoVO.asString("NOMEUSU"),
                        TimeUtils.formataDDMMYYYYHHMMSS((Object) portalImportacaoVO.asTimestamp("AD_DHUSURECEB"))));
            }
            String strXmlCTe = new String(portalImportacaoVO.asClob("XML"));
            strXmlCTe = strXmlCTe.replace("<?xml version=\"1.0\" encoding=\"UTF-8\"?>", "");
            final Document docResponse = XMLUtils.buildDocumentFromString(strXmlCTe);
            final Element xmlElem = docResponse.getRootElement();
            final Element emitElem = XMLUtils.SimpleXPath.selectSingleNode(xmlElem, ".//emit");
            final String cnpjEmitente = XMLUtils.SimpleXPath.getNodeText(emitElem, "CNPJ");
            final String xNome = XMLUtils.SimpleXPath.getNodeText(emitElem, "//xNome");
            final Element enderEmitElem = XMLUtils.SimpleXPath.selectSingleNode(xmlElem, ".//enderEmit");
            final String xMunEmitente = XMLUtils.SimpleXPath.getNodeText(enderEmitElem, "xMun");
            final String ufEmit = XMLUtils.SimpleXPath.getNodeText(enderEmitElem, "UF");
            final String situacaoCTe = portalImportacaoVO.asString("SITUACAOCTE");
            final double vlrCTe = portalImportacaoVO.asDouble("VLRNOTA");
            BigDecimal codParcForn = portalImportacaoVO.asBigDecimalOrZero("CODPARC");
            final BigDecimal codEmp = portalImportacaoVO.asBigDecimal("CODEMP");
            final BigDecimal countTemEmitenteBase = NativeSql.getBigDecimal("COUNT(1)", "TGFPAR", "CGC_CPF = ?",
                    new Object[] { cnpjEmitente });
            if (codParcForn.intValue() == 0) {
                boolean temParceiroForn = false;
                if (countTemEmitenteBase.intValue() > 0) {
                    final Collection<DynamicVO> parceiroFornsVO = (Collection<DynamicVO>) ewf
                            .findByDynamicFinderAsVO(new FinderWrapper("Parceiro", "this.CGC_CPF = ?",
                                    new Object[] { countTemEmitenteBase }));
                    if (parceiroFornsVO != null && parceiroFornsVO.size() > 0) {
                        codParcForn = parceiroFornsVO.iterator().next().asBigDecimal("CODPARC");
                        temParceiroForn = true;
                    }
                }
                if (!temParceiroForn) {
                    final String msg3 = "O Emitente do CTE selecionado (%s \u2013 %s \u2013 %s \u2013 %s) n\u00e3o est\u00e1 cadastrado na base de transportadoras do sistema.\nRealizar o cadastro do parceiro transportador para posteriormente prosseguir com a entrada do CTE.";
                    throw new Exception(String.format(msg3, xNome, cnpjEmitente, xMunEmitente, ufEmit));
                }
            }
            final DynamicVO parceiroFornVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Parceiro",
                    new Object[] { codParcForn });
            final BigDecimal codTranspPri = parceiroFornVO.asBigDecimalOrZero("AD_TRANSPPRI");
            final String nomeForn = parceiroFornVO.asString("NOMEPARC");
            final String razaoForn = parceiroFornVO.asString("RAZAOSOCIAL");
            if (codTranspPri.intValue() == 0) {
                throw new Exception(String.format(
                        "A Transportadora do CTe lido %s-%s-%s n\u00e3o est\u00e1 com o campo de Transportadora Principal preenchida em seu cadastro.\nRealize a atualiza\u00e7\u00e3o do cadastro da transportadora para conseguir inserir os CTes vinculados a ela.",
                        codParcForn.toString(), nomeForn, razaoForn));
            }
            if (codFornGrid.intValue() > 0 && codTranspPri.intValue() != codFornGrid.intValue()) {
                final DynamicVO parceiroFrnVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Parceiro",
                        new Object[] { codFornGrid });
                throw new Exception(String.format(
                        "O CTe lido n\u00e3o pertence ao fornecedor %s-%s-%s dos ctes ja lidos no popup",
                        codFornGrid.toString(), parceiroFrnVO.asString("NOMEPARC"),
                        parceiroFrnVO.asString("RAZAOSOCIAL")));
            }
            final DynamicVO transportadoraPrincipalVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Parceiro",
                    new Object[] { codTranspPri });
            final String nomeTransPri = transportadoraPrincipalVO.asString("NOMEPARC");
            final String razaoTransPri = transportadoraPrincipalVO.asString("RAZAOSOCIAL");
            final StringBuffer sbMsgCadTransIncompleto = new StringBuffer();
            if (transportadoraPrincipalVO.asInt("AD_PAGCOBFRETE") == 0) {
                sbMsgCadTransIncompleto.append("Prazo de Pagamento Fretes");
            }
            if (StringUtils.getEmptyAsNull(transportadoraPrincipalVO.asString("AD_FORMCOBFRETE")) == null) {
                if (sbMsgCadTransIncompleto.toString().length() > 0) {
                    sbMsgCadTransIncompleto.append(", ");
                }
                sbMsgCadTransIncompleto.append("Formato de Cobran\u00e7a Frete");
            }
            if (StringUtils.getEmptyAsNull(transportadoraPrincipalVO.asString("AD_TIPCOBFRETE")) == null) {
                if (sbMsgCadTransIncompleto.toString().length() > 0) {
                    sbMsgCadTransIncompleto.append(", ");
                }
                sbMsgCadTransIncompleto.append("Tipo Cobran\u00e7a Frete");
            }
            if (sbMsgCadTransIncompleto.toString().length() > 0) {
                throw new Exception(String.format(
                        "Informa\u00e7\u00f5es da transportadora do CTe %s-%s-%s incompletas no cadastro.\nRealizar a atualiza\u00e7\u00e3o do(s) campo(s) (%s) no cadastro da transportadora informada.",
                        codTranspPri.toString(), nomeTransPri, razaoTransPri, sbMsgCadTransIncompleto.toString()));
            }
            final String tipoDocCte = XMLUtils.SimpleXPath.getNodeText(xmlElem, ".//tpCTe");
            final String nroCTe = XMLUtils.SimpleXPath.getNodeText(xmlElem, ".//nCT");
            final String cnpjDestinatario = this.getCNPJFromSource(xmlElem, "//dest");
            final BigDecimal cfop = this
                    .getValueOrZero(XMLUtils.SimpleXPath.selectSingleNode(xmlElem, ".//CFOP").getText());
            final String natOp = XMLUtils.SimpleXPath.getNodeText(xmlElem, "//infCte//ide//natOp");
            String strSituacaoCTe = "";
            if (StringUtils.getEmptyAsNull(situacaoCTe) != null) {
                final String descrSituacaoCTe = this.getDescriptionFieldOpc("TGFIXN", "SITUACAOCTE", situacaoCTe);
                if (StringUtils.getEmptyAsNull(descrSituacaoCTe) != null) {
                    strSituacaoCTe = descrSituacaoCTe;
                }
            }
            if (XMLUtils.SimpleXPath.getNodeText(xmlElem, ".//protCTe//infProt//cStat") != null) {
                strSituacaoCTe = XMLUtils.SimpleXPath.getNodeText(xmlElem, ".//protCTe//infProt//xMotivo");
            }
            final List<String> chavesNFe = new ArrayList<String>();
            if (!StringUtils.isEmpty(tipoDocCte)) {
                List<Element> nfRefs = null;
                switch (Integer.valueOf(tipoDocCte)) {
                    case 3: {
                        nfRefs = (List<Element>) XMLUtils.SimpleXPath.selectNodes(xmlElem, ".//infCteSub");
                        break;
                    }
                    case 1: {
                        nfRefs = (List<Element>) XMLUtils.SimpleXPath.selectNodes(xmlElem, ".//infCteComp");
                        break;
                    }
                    case 2: {
                        nfRefs = (List<Element>) XMLUtils.SimpleXPath.selectNodes(xmlElem, ".//infCteAnu");
                        break;
                    }
                    default: {
                        nfRefs = (List<Element>) XMLUtils.SimpleXPath.selectNodes(xmlElem,
                                ".//CTe//infCte//infCTeNorm//infDoc//infNFe");
                        break;
                    }
                }
                for (final Element nfRef : nfRefs) {
                    if (Integer.valueOf(tipoDocCte) == 0) {
                        final String chave = StringUtils
                                .getNullAsEmpty(XMLUtils.SimpleXPath.getNodeText(nfRef, ".//chave"));
                        if (!StringUtils.isNotEmpty((Object) chave)) {
                            continue;
                        }
                        chavesNFe.add(chave);
                    }
                }
            }
            final Map<BigDecimal, String> chaveNFeEncontrada = new HashMap<BigDecimal, String>();

            if (chavesNFe.size() > 0) {
                if (!aceitaEntradaCteNFeNaoEncontrada) {
                    final StringBuffer sbErrorChaveNFeNotExistsSocialCteNFeLig = new StringBuffer();
                    for (final String chaveNFeVinc : chavesNFe) {
                        final Collection<DynamicVO> socialCTeNFeLig = (Collection<DynamicVO>) ewf
                                .findByDynamicFinderAsVO(
                                        new FinderWrapper("AD_SOCIALCTENFESLIG",
                                                "this.CHAVECTE = ? AND this.CHAVENFE = ?",
                                                new Object[] { chaveAcesso, chaveNFeVinc }));
                        if (socialCTeNFeLig == null || socialCTeNFeLig.size() == 0) {
                            if (sbErrorChaveNFeNotExistsSocialCteNFeLig.toString().length() > 0) {
                                sbErrorChaveNFeNotExistsSocialCteNFeLig.append(", ");
                            }
                            sbErrorChaveNFeNotExistsSocialCteNFeLig.append(chaveNFeVinc);
                        }
                    }
                    if (sbErrorChaveNFeNotExistsSocialCteNFeLig.toString().length() > 0) {
                        final String msgError = String.format(
                                "O CTe <b>(%s)</b> lan\u00e7ado possui a(s) NFe(s) <b>(%s)</b>, vinculada(s) ao XML do CTE, por\u00e9m n\u00e3o inclu\u00edda(s) na tabela de NFe(s) ligadas ao CTe (AD_SOCIALCTENFESLIG).</br></br><b>Verifique com o T.I o motivo da(s) NFe(s) n\u00e3o estar inclu\u00edda nesta tabela para ent\u00e3o proceder com o lan\u00e7amento deste CTe.</b>",
                                chaveAcesso, sbErrorChaveNFeNotExistsSocialCteNFeLig.toString());
                        throw new Exception(msgError);
                    }
                }
                final List<String> chaveNFeNaoEncontrada = new ArrayList<String>();
                final Element nfeNaoEncontradaElem = new Element("NFeNaoEncontrada");
                XMLUtils.addContentElement(nfeNaoEncontradaElem, "NROCTE", (Object) nroCTe);
                XMLUtils.addContentElement(nfeNaoEncontradaElem, "CHAVECTE", (Object) chaveAcesso);
                XMLUtils.addContentElement(nfeNaoEncontradaElem, "CNPJEMISS", (Object) cnpjEmitente);
                final Element infoEntitiesElement = new Element("entities");
                for (final String chaveNFeVinc2 : chavesNFe) {
                    final Collection<DynamicVO> cabecalhoNotaNFVinc = (Collection<DynamicVO>) ewf
                            .findByDynamicFinderAsVO(new FinderWrapper("CabecalhoNota",
                                    "this.CHAVENFE = ? AND NVL(this.STATUSNFE,'X') = (CASE WHEN this.TIPMOV = 'V' THEN 'A' ELSE NVL(this.STATUSNFE,'X') END)",
                                    new Object[] { chaveNFeVinc2 }));
                    if (cabecalhoNotaNFVinc == null || cabecalhoNotaNFVinc.size() == 0) {
                        final String cnpj = chaveNFeVinc2.substring(6, 20);
                        final String nroNota = chaveNFeVinc2.substring(25, 34);
                        final Collection<DynamicVO> parceiros = (Collection<DynamicVO>) ewf
                                .findByDynamicFinderAsVO(
                                        new FinderWrapper("Parceiro", "this.CGC_CPF = ?", new Object[] { cnpj }));
                        BigDecimal codParc = BigDecimal.ZERO;
                        String razaoSocial = "CNPJ sem cadastro no sistema";
                        if (parceiros != null && parceiros.size() > 0) {
                            final DynamicVO parceiroVO = parceiros.iterator().next();
                            codParc = parceiroVO.asBigDecimal("CODPARC");
                            razaoSocial = parceiroVO.asString("RAZAOSOCIAL");
                        }
                        final StringBuffer sb = new StringBuffer();
                        sb.append("Cliente (").append(cnpj).append("-").append(codParc).append("-").append(razaoSocial)
                                .append(")");
                        final Element entityElem = new Element("entity");
                        XMLUtils.addContentElement(entityElem, "MSG", (Object) sb.toString());
                        XMLUtils.addContentElement(entityElem, "CHAVENFE", (Object) chaveNFeVinc2);
                        XMLUtils.addContentElement(entityElem, "CNPJ", (Object) cnpj);
                        XMLUtils.addContentElement(entityElem, "NUMNOTA", (Object) nroNota);
                        XMLUtils.addContentElement(entityElem, "CODPARC", (Object) codParc);
                        XMLUtils.addContentElement(entityElem, "RAZAOSOCIAL", (Object) razaoSocial);
                        infoEntitiesElement.addContent((Content) entityElem);
                        chaveNFeNaoEncontrada.add(chaveNFeVinc2);
                    } else {
                        final DynamicVO cabNFVincVO = cabecalhoNotaNFVinc.iterator().next();
                        final BigDecimal nuNotaVinc = cabNFVincVO.asBigDecimal("NUNOTA");
                        chaveNFeEncontrada.put(nuNotaVinc, chaveNFeVinc2);
                    }
                }
                nfeNaoEncontradaElem.addContent((Content) infoEntitiesElement);
                if (chaveNFeNaoEncontrada.size() > 0) {
                    if (!aceitaEntradaCteNFeNaoEncontrada) {
                        throw new Exception(
                                "O par\u00e2metro para aceitar entrada de CTe com nota n\u00e3o encontrada n\u00e3o est\u00e1 marcado, realizar a corre\u00e7\u00e3o do CTe ou verificar o porque da nota mostrada n\u00e3o estar no sistema e contatar o gestor da \u00e1rea para verificar a necessidade de marcar a op\u00e7\u00e3o de aceitar entrada do cte");
                    }
                    if (!retNFes) {
                        ServiceContext.getCurrent().addClientEvent("me.handz.caller.popup.nfe.nao.encontrada",
                                nfeNaoEncontradaElem);
                        throw (ServiceCanceledException) SKError.registry(TSLevel.ERROR, "CORE_E06302",
                                (Throwable) new ServiceCanceledException());
                    }
                    JdbcWrapper jdbc = null;
                    try {
                        jdbc = ewf.getJdbcWrapper();
                        jdbc.openSession();
                        final NativeSql sqlDeleteNFTemp = new NativeSql(jdbc);
                        sqlDeleteNFTemp.appendSql("DELETE FROM LGNFENENCCTE_TEMP WHERE CHAVECTE = :CHAVECTE");
                        sqlDeleteNFTemp.setNamedParameter("CHAVECTE", (Object) chaveAcesso);
                        sqlDeleteNFTemp.executeUpdate();
                        final NativeSql sqlInsertNFTemp = new NativeSql(jdbc);
                        sqlInsertNFTemp.appendSql(
                                "INSERT INTO LGNFENENCCTE_TEMP(CHAVENFE, NUNOTA, NRONOTA, STATUSNOTA, CHAVECTE, NROCTE, CNPJEMISSOR, CNPJDEST) ");
                        sqlInsertNFTemp.appendSql(
                                " VALUES (:CHAVENFE, :NUNOTA, :NRONOTA, :STATUSNOTA, :CHAVECTE, :NROCTE, :CNPJEMISSOR, :CNPJDEST)");
                        sqlInsertNFTemp.setReuseStatements(true);
                        for (final String chaveNFe : chaveNFeNaoEncontrada) {
                            final String cnpj2 = chaveNFe.substring(6, 20);
                            final String nroNota2 = chaveNFe.substring(25, 34);
                            final Collection<DynamicVO> cabecalhoNotaNFVinc2 = (Collection<DynamicVO>) ewf
                                    .findByDynamicFinderAsVO(new FinderWrapper("CabecalhoNota",
                                            "this.CHAVENFE = ? AND this.STATUSNOTA = 'L' AND this.STATUSNFE = 'A'",
                                            new Object[] { chaveNFe }));
                            sqlInsertNFTemp.setNamedParameter("CHAVENFE", (Object) chaveNFe);
                            sqlInsertNFTemp.setNamedParameter("NRONOTA", (Object) nroNota2);
                            sqlInsertNFTemp.setNamedParameter("CHAVECTE", (Object) chaveAcesso);
                            sqlInsertNFTemp.setNamedParameter("NROCTE", (Object) nroCTe);
                            sqlInsertNFTemp.setNamedParameter("CNPJEMISSOR", (Object) cnpjEmitente);
                            sqlInsertNFTemp.setNamedParameter("CNPJDEST", (Object) cnpj2);
                            if (cabecalhoNotaNFVinc2 == null || cabecalhoNotaNFVinc2.size() == 0) {
                                sqlInsertNFTemp.setNamedParameter("NUNOTA", (Object) null);
                                sqlInsertNFTemp.setNamedParameter("STATUSNOTA", (Object) null);
                            } else {
                                final DynamicVO cabVO = cabecalhoNotaNFVinc2.iterator().next();
                                sqlInsertNFTemp.setNamedParameter("NUNOTA", (Object) cabVO.asBigDecimal("NUNOTA"));
                                sqlInsertNFTemp.setNamedParameter("STATUSNOTA", (Object) cabVO.asString("STATUSNOTA"));
                            }
                            sqlInsertNFTemp.executeUpdate();
                        }
                    } finally {
                        JdbcWrapper.closeSession(jdbc);
                    }
                    JdbcWrapper.closeSession(jdbc);
                }
            } else if (!aceitaEntradaCteNFeNaoEncontrada) {
                final String msgError2 = String.format(
                        "O CTE (%s) lan\u00e7ado n\u00e3o possui NFE vinculada a ele. Verifique a qual NFE o CTE refere-se e comunique com a transportadora para cancelar o referido CTE e emitir outro realizando a refer\u00eancia \u00e0 NFE devida.",
                        chaveAcesso);
                throw new Exception(msgError2);
            }
            if (!retFreteCombinado) {
                double vlrTotalFreteNegociado = 0.0;
                double vlrSaldoFreteCTe = vlrCTe;
                final Element recallerElem = new Element("recallerElem");
                final Element entitiesElem = new Element("entities");
                boolean temFreteDivergente = false;
                final Map<BigDecimal, Double> notasComFreteNegociados = new HashMap<BigDecimal, Double>();
                final Map<BigDecimal, Double> notasSemFreteNegociados = new HashMap<BigDecimal, Double>();
                final Map<BigDecimal, String> notasFretePorChaveNFe = new HashMap<BigDecimal, String>();
                final Map<BigDecimal, Double> notasPelaTabelaTransportadora = new HashMap<BigDecimal, Double>();
                for (final Map.Entry<BigDecimal, String> entry : chaveNFeEncontrada.entrySet()) {
                    final BigDecimal nunota = entry.getKey();
                    final DynamicVO cabNFeVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("CabecalhoNota",
                            new Object[] { nunota });
                    Collection<DynamicVO> notasFreteNegociados = (Collection<DynamicVO>) ewf
                            .findByDynamicFinderAsVO(new FinderWrapper("AD_TLANCFRENEGNF",
                                    "this.CODPARCTRANSP = ? AND this.CODPARC = ? AND this.NUNOTA = ?",
                                    new Object[] { codTranspPri, cabNFeVO.asBigDecimal("CODPARC"), nunota }));
                    if (notasFreteNegociados == null || notasFreteNegociados.size() == 0) {
                        notasFreteNegociados = (Collection<DynamicVO>) ewf
                                .findByDynamicFinderAsVO(new FinderWrapper("AD_TLANCFRENEGNF",
                                        "this.CODPARCTRANSP = ? AND this.CODPARC = ? AND this.NUNOTA = ?",
                                        new Object[] { codParcForn, cabNFeVO.asBigDecimal("CODPARC"), nunota }));
                    }
                    if (notasFreteNegociados != null && notasFreteNegociados.size() > 0) {
                        for (final DynamicVO notasFreteNegociadoVO : notasFreteNegociados) {
                            final double vlrFreteNegociado = notasFreteNegociadoVO.asDouble("VLRFRETENEG");
                            vlrTotalFreteNegociado += vlrFreteNegociado;
                            notasComFreteNegociados.put(notasFreteNegociadoVO.asBigDecimal("NUNOTA"),
                                    vlrFreteNegociado);
                        }
                    } else {
                        notasSemFreteNegociados.put(nunota, cabNFeVO.asDouble("VLRNOTA"));
                    }
                }
                if (vlrTotalFreteNegociado > 0.0) {
                    vlrSaldoFreteCTe = vlrCTe - vlrTotalFreteNegociado;
                }
                if (vlrSaldoFreteCTe > 0.0) {
                    double pesoTotal = 0.0;
                    final Map<BigDecimal, Double> pesoPorNF = new HashMap<BigDecimal, Double>();
                    for (final Map.Entry<BigDecimal, Double> nfSemFreteNegociado : notasSemFreteNegociados.entrySet()) {
                        final BigDecimal nunota2 = nfSemFreteNegociado.getKey();
                        final double vlrNF = nfSemFreteNegociado.getValue();
                        final double peso = vlrNF * vlrSaldoFreteCTe;
                        pesoTotal += peso;
                        pesoPorNF.put(nunota2, peso);
                    }
                    final Map<BigDecimal, Double> proporcionalPorNFMap = new HashMap<BigDecimal, Double>();
                    for (final Map.Entry<BigDecimal, Double> pesoNFMap : pesoPorNF.entrySet()) {
                        final BigDecimal nunota3 = pesoNFMap.getKey();
                        final double peso2 = pesoNFMap.getValue();
                        final double media = BigDecimalUtil.getRoundedDouble(peso2 / pesoTotal * 100.0, 2);
                        final double vlrProporcional = BigDecimalUtil.getRoundedDouble(vlrSaldoFreteCTe * media / 100.0,
                                2);
                        proporcionalPorNFMap.put(nunota3, vlrProporcional);
                    }
                    for (final Map.Entry<BigDecimal, Double> proporcionalPorNF : proporcionalPorNFMap.entrySet()) {
                        final BigDecimal nuNota = proporcionalPorNF.getKey();
                        if (notasComFreteNegociados.get(nuNota) != null) {
                            continue;
                        }
                        final Collection<DynamicVO> fretePorChaveNFe = (Collection<DynamicVO>) ewf
                                .findByDynamicFinderAsVO(
                                        new FinderWrapper("AD_FRETEPORNFE", "this.NUNOTA = ?",
                                                new Object[] { nuNota }));
                        if (fretePorChaveNFe == null || fretePorChaveNFe.size() <= 0) {
                            continue;
                        }
                        final double vlrProporcionalPorNF = proporcionalPorNF.getValue();
                        final DynamicVO cabNFeVO2 = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("CabecalhoNota",
                                new Object[] { nuNota });
                        final BigDecimal numNota = cabNFeVO2.asBigDecimalOrZero("NUMNOTA");
                        final BigDecimal vlrNota = cabNFeVO2.asBigDecimal("VLRNOTA");
                        final BigDecimal codCliente = cabNFeVO2.asBigDecimal("CODPARC");
                        final DynamicVO fretePorChaveNFeVO = fretePorChaveNFe.iterator().next();
                        final double vlrCalculado = fretePorChaveNFeVO.asDouble("VLRFRETETABELA");
                        final String chaveNFe2 = fretePorChaveNFeVO.asString("CHAVENFE");
                        boolean valorDivergente = false;
                        boolean isSaveDivergenciaAutomatica = false;
                        notasFretePorChaveNFe.put(nuNota, chaveNFe2);
                        vlrTotTabelaCteLanc += vlrCalculado;
                        final DynamicVO clienteVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Parceiro",
                                new Object[] { codCliente });
                        BigDecimal vlrDiff = BigDecimal.ZERO;
                        if (vlrProporcionalPorNF > vlrCalculado) {
                            vlrDiff = BigDecimalUtil.valueOf(vlrProporcionalPorNF)
                                    .subtract(BigDecimalUtil.valueOf(vlrCalculado));
                            if (vlrToleranciaDiffFreteCalc.doubleValue() > 0.0 && vlrDiff.doubleValue() > 0.0
                                    && vlrDiff.doubleValue() <= vlrToleranciaDiffFreteCalc.doubleValue()) {
                                isSaveDivergenciaAutomatica = true;
                            }
                            valorDivergente = true;
                        }
                        if (isSaveDivergenciaAutomatica) {
                            this.saveFreteDivergente(codUsuLogado, chaveAcesso, BigDecimalUtil.valueOf(nroCTe),
                                    cnpjEmitente, cnpjDestinatario, chaveNFe2, nuNota, BigDecimalUtil.valueOf(vlrCTe),
                                    BigDecimalUtil.valueOf(vlrProporcionalPorNF), BigDecimalUtil.valueOf(vlrCalculado),
                                    BigDecimal.ZERO, BigDecimalUtil.getRounded(vlrDiff, 2), "");
                        } else {
                            if (!valorDivergente) {
                                continue;
                            }
                            final StringBuffer sbMsg = new StringBuffer();
                            sbMsg.append("O valor do frete cobrado sobre a NFe (");
                            sbMsg.append("Nro \u00danico: ").append(nuNota.toString()).append(", ");
                            sbMsg.append("Nro nota: ").append(numNota).append(", ");
                            sbMsg.append("Cliente: ").append(codCliente.toString()).append(", ")
                                    .append(clienteVO.asString("RAZAOSOCIAL")).append("-")
                                    .append(clienteVO.asString("NOMEPARC")).append(")");
                            sbMsg.append(" no valor de R$ ")
                                    .append(BigDecimalUtil.formatCurrency(BigDecimalUtil.valueOf(vlrProporcionalPorNF),
                                            2))
                                    .append(" est\u00e1 maior que o valor correto de acordo com ");
                            sbMsg.append(" a tabela de Frete por Chave NFe (").append(chaveNFe2).append(")");
                            sbMsg.append(", em que o valor correto deveria ser R$ ")
                                    .append(BigDecimalUtil.formatCurrency(BigDecimalUtil.valueOf(vlrCalculado), 2));
                            final Element entityElem2 = new Element("entity");
                            XMLUtils.addContentElement(entityElem2, "MSG", (Object) sbMsg.toString());
                            XMLUtils.addContentElement(entityElem2, "CHAVECTE", (Object) chaveAcesso);
                            XMLUtils.addContentElement(entityElem2, "NROCTE", (Object) nroCTe);
                            XMLUtils.addContentElement(entityElem2, "CNPJEMISSOR", (Object) cnpjEmitente);
                            XMLUtils.addContentElement(entityElem2, "CNPJDESTINATARIO", (Object) cnpjDestinatario);
                            XMLUtils.addContentElement(entityElem2, "CHAVENFE", (Object) chaveNFe2);
                            XMLUtils.addContentElement(entityElem2, "NUNOTANFE", (Object) nuNota);
                            XMLUtils.addContentElement(entityElem2, "VLRTOTNFE", (Object) vlrNota);
                            XMLUtils.addContentElement(entityElem2, "VLRTOTCTE",
                                    (Object) BigDecimalUtil.valueOf(vlrCTe));
                            XMLUtils.addContentElement(entityElem2, "VLRPROPFRETENFE",
                                    (Object) BigDecimalUtil.valueOf(vlrProporcionalPorNF));
                            XMLUtils.addContentElement(entityElem2, "VLRCALCULADO",
                                    (Object) BigDecimalUtil.valueOf(vlrCalculado));
                            XMLUtils.addContentElement(entityElem2, "VLRLANCMANUAL", (Object) BigDecimal.ZERO);
                            XMLUtils.addContentElement(entityElem2, "USULANCMANUAL", (Object) "");
                            XMLUtils.addContentElement(entityElem2, "VLRDIFERENCA",
                                    (Object) BigDecimalUtil.getRounded(vlrDiff, 2));
                            XMLUtils.addContentElement(entityElem2, "vlrTotTabelaCteLanc",
                                    (Object) vlrTotTabelaCteLanc);
                            entitiesElem.addContent((Content) entityElem2);
                            temFreteDivergente = true;
                        }
                    }
                    for (final Map.Entry<BigDecimal, Double> proporcionalPorNF : proporcionalPorNFMap.entrySet()) {
                        final BigDecimal nuNota = proporcionalPorNF.getKey();
                        if (notasComFreteNegociados.get(nuNota) == null) {
                            if (notasFretePorChaveNFe.get(nuNota) != null) {
                                continue;
                            }
                            double vlrProporcionalPorNF2 = proporcionalPorNF.getValue();
                            final DynamicVO cabNFeVO3 = (DynamicVO) ewf
                                    .findEntityByPrimaryKeyAsVO("CabecalhoNota", new Object[] { nuNota });
                            final String chaveNFe3 = cabNFeVO3.asString("CHAVENFE");
                            final BigDecimal numNota = cabNFeVO3.asBigDecimalOrZero("NUMNOTA");
                            final BigDecimal codCidDestino = (cabNFeVO3.asInt("CODCIDENTREGA") > 0)
                                    ? cabNFeVO3.asBigDecimal("CODCIDENTREGA")
                                    : cabNFeVO3.asBigDecimalOrZero("CODCIDDESTINO");
                            final BigDecimal codCliente = cabNFeVO3.asBigDecimal("CODPARC");
                            final BigDecimal vlrNota2 = cabNFeVO3.asBigDecimal("VLRNOTA");
                            final Timestamp dtFatur = cabNFeVO3.asTimestamp("DTFATUR");
                            final DynamicVO topVO = cabNFeVO3.asDymamicVO("TipoOperacao");
                            final DynamicVO clienteVO2 = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Parceiro",
                                    new Object[] { codCliente });
                            final BigDecimal codEmpEmiss = cabNFeVO3.asBigDecimal("CODEMP");
                            final DynamicVO empresaVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Empresa",
                                    new Object[] { codEmpEmiss });
                            final BigDecimal codCidOrigem = empresaVO.asBigDecimal("CODCID");
                            final DynamicVO cidadeOrigemVO = (DynamicVO) ewf
                                    .findEntityByPrimaryKeyAsVO("Cidade", new Object[] { codCidOrigem });
                            final DynamicVO estadoOrigemVO = cidadeOrigemVO.asDymamicVO("UnidadeFederativa");
                            final DynamicVO cidadeDestinoVO = (DynamicVO) ewf
                                    .findEntityByPrimaryKeyAsVO("Cidade", new Object[] { codCidDestino });
                            final DynamicVO estadoDestinoVO = cidadeDestinoVO.asDymamicVO("UnidadeFederativa");
                            final StringBuffer sbMessageError = new StringBuffer();
                            sbMessageError.append("O CTe lan\u00e7ado (").append(chaveAcesso)
                                    .append("), possui a Nota Fiscal Vinculada ").append("(Nro \u00danico: ")
                                    .append(nuNota)
                                    .append(" \u2013 Nro Nota: ").append(numNota);
                            sbMessageError.append(" - Dt Emiss\u00e3o: ")
                                    .append(TimeUtils.formataDDMMYYYYHHMMSS((Object) dtFatur));
                            sbMessageError.append(" - Opera\u00e7\u00e3o: ")
                                    .append(topVO.asBigDecimal("CODTIPOPER").toString()).append("-")
                                    .append(topVO.asString("DESCROPER"));
                            sbMessageError.append(" - Cliente: ").append(clienteVO2.asBigDecimal("CODPARC").toString())
                                    .append("-").append(clienteVO2.asString("RAZAOSOCIAL"));
                            sbMessageError.append(" - Origem: ").append(codCidOrigem.toString()).append("-")
                                    .append(cidadeOrigemVO.asString("NOMECID")).append("-")
                                    .append(estadoOrigemVO.asString("UF")).append(" do emissor da nota");
                            sbMessageError.append(" - Destino: ").append(codCidDestino.toString()).append("-")
                                    .append(cidadeDestinoVO.asString("NOMECID")).append("-")
                                    .append(estadoDestinoVO.asString("UF")).append(" do cliente) ");
                            final Collection<DynamicVO> transportadoraFrete = (Collection<DynamicVO>) ewf
                                    .findByDynamicFinderAsVO(new FinderWrapper("TransportadoraCalculoFrete",
                                            "this.CODPARC = ?", new Object[] { codParcForn }));
                            if (transportadoraFrete == null || transportadoraFrete.size() == 0) {
                                sbMessageError.append(
                                        "n\u00e3o possui Tabela de Frete cadastrada. Realize o cadastro da tabela de frete e vincule a transportadora principal da transportadora do CTE a ela.");
                                throw new Exception(sbMessageError.toString());
                            }
                            final DynamicVO transportadoraFreteVO = transportadoraFrete.iterator().next();
                            final BigDecimal nuCfr = transportadoraFreteVO.asBigDecimal("NUCFR");
                            final BigDecimal vlrColeta = transportadoraFreteVO.asBigDecimalOrZero("AD_COLETA");
                            final BigDecimal percGris = transportadoraFreteVO.asBigDecimalOrZero("AD_PERCGRIS");
                            final BigDecimal vlrMinGris = transportadoraFreteVO.asBigDecimalOrZero("AD_VLRMINGRIS");
                            final BigDecimal vlrTas = transportadoraFreteVO.asBigDecimalOrZero("AD_TAS");
                            final BigDecimal percIcms = transportadoraFreteVO.asBigDecimalOrZero("AD_PERCICMS");
                            final DynamicVO tabCalcFreteVO = (DynamicVO) ewf
                                    .findEntityByPrimaryKeyAsVO("TabelaCalculoFrete", new Object[] { nuCfr });
                            final Collection<DynamicVO> rotasCalcFrete = (Collection<DynamicVO>) ewf
                                    .findByDynamicFinderAsVO(
                                            new FinderWrapper("RotaCalculoFrete",
                                                    "this.NUCFR = ? AND this.CODCIDDEST = ? ",
                                                    new Object[] { nuCfr, codCidDestino }));
                            if (rotasCalcFrete == null || rotasCalcFrete.size() == 0) {
                                sbMessageError.append("n\u00e3o possui Rota cadastrada na Tabela de Frete (")
                                        .append(nuCfr.toString()).append("-")
                                        .append(tabCalcFreteVO.asString("DESCRCALCFRET"))
                                        .append("). Realize o cadastro da rota para que o CTE possa ser lan\u00e7ado");
                                throw new Exception(sbMessageError.toString());
                            }
                            notasPelaTabelaTransportadora.put(nuNota, vlrNota2.doubleValue());
                            final DynamicVO rotasCalcFreteVO = rotasCalcFrete.iterator().next();
                            if (rotasCalcFreteVO.asBigDecimal("PERCENTUAL") == null
                                    || rotasCalcFreteVO.asBigDecimal("VLRMIN") == null) {
                                sbMessageError.append("possui Rota cadastrada na Tabela de Frete (")
                                        .append(nuCfr.toString()).append("-")
                                        .append(tabCalcFreteVO.asString("DESCRCALCFRET")).append("), ");
                                sbMessageError.append(
                                        "por\u00e9m o campo (Percentual Tabela e/ou Vlr M\u00ednimo de Frete Cobrado) n\u00e3o est\u00e3o preenchidos. Preencha os campos da rota para que o CTE possa ser lan\u00e7ado.");
                                throw new Exception(sbMessageError.toString());
                            }
                            final double percRotaFrete = rotasCalcFreteVO.asDouble("PERCENTUAL");
                            double vlrCalculado2 = BigDecimalUtil
                                    .getRoundedDouble(vlrNota2.doubleValue() * percRotaFrete / 100.0, 2);
                            boolean valorDivergente2 = false;
                            boolean isSaveDivergenciaAutomatica2 = false;
                            BigDecimal vlrDiff2 = BigDecimal.ZERO;
                            final double calcVlrGris = BigDecimalUtil
                                    .getRoundedDouble(percGris.doubleValue() / 100.0 * vlrCalculado2, 2);
                            final double vlrGris = (calcVlrGris < vlrMinGris.doubleValue()) ? vlrMinGris.doubleValue()
                                    : calcVlrGris;
                            final double calcPercIcms = (vlrCalculado2 + vlrColeta.doubleValue() + vlrGris
                                    + vlrTas.doubleValue())
                                    * BigDecimalUtil.getRoundedDouble(percIcms.doubleValue() / 100.0, 2);
                            vlrCalculado2 = BigDecimalUtil.getRoundedDouble(
                                    vlrCalculado2 + vlrColeta.doubleValue() + vlrGris + vlrTas.doubleValue()
                                            + calcPercIcms,
                                    2);
                            if (vlrCalculado2 < rotasCalcFreteVO.asDouble("VLRMIN")) {
                                vlrCalculado2 = rotasCalcFreteVO.asDouble("VLRMIN");
                            }
                            vlrTotTabelaCteLanc += vlrCalculado2;
                            vlrProporcionalPorNF2 = BigDecimalUtil.getRoundedDouble(vlrProporcionalPorNF2, 2);
                            if (vlrProporcionalPorNF2 > vlrCalculado2
                                    && vlrProporcionalPorNF2 > rotasCalcFreteVO.asDouble("VLRMIN")) {
                                vlrDiff2 = BigDecimalUtil.valueOf(vlrProporcionalPorNF2)
                                        .subtract(BigDecimalUtil.valueOf(vlrCalculado2));
                                if (vlrToleranciaDiffFreteCalc.doubleValue() > 0.0 && vlrDiff2.doubleValue() > 0.0
                                        && vlrDiff2.doubleValue() <= vlrToleranciaDiffFreteCalc.doubleValue()) {
                                    isSaveDivergenciaAutomatica2 = true;
                                }
                                valorDivergente2 = true;
                            }
                            if (isSaveDivergenciaAutomatica2) {
                                this.saveFreteDivergente(codUsuLogado, chaveAcesso, BigDecimalUtil.valueOf(nroCTe),
                                        cnpjEmitente, cnpjDestinatario, chaveNFe3, nuNota,
                                        BigDecimalUtil.valueOf(vlrCTe),
                                        BigDecimalUtil.valueOf(vlrProporcionalPorNF2),
                                        BigDecimalUtil.valueOf(vlrCalculado2), BigDecimal.ZERO,
                                        BigDecimalUtil.getRounded(vlrDiff2, 2), "");
                            } else {
                                if (!valorDivergente2) {
                                    continue;
                                }
                                final StringBuffer sbMsg2 = new StringBuffer();
                                sbMsg2.append("O valor do frete cobrado sobre a NFe (");
                                sbMsg2.append("Nro \u00danico: ").append(nuNota.toString()).append(", ");
                                sbMsg2.append("Nro nota: ").append(numNota).append(", ");
                                sbMsg2.append("Cliente: ").append(codCliente.toString()).append(", ")
                                        .append(clienteVO2.asString("RAZAOSOCIAL")).append("-")
                                        .append(clienteVO2.asString("NOMEPARC")).append(")");
                                sbMsg2.append(" no valor de R$ ").append(
                                        BigDecimalUtil.formatCurrency(BigDecimalUtil.valueOf(vlrProporcionalPorNF2), 2))
                                        .append(" est\u00e1 maior que o valor correto de acordo com ");
                                sbMsg2.append(" a tabela de cobran\u00e7a da transportadora (");
                                sbMsg2.append(codTranspPri.toString()).append("-").append(razaoTransPri).append("-")
                                        .append(nomeTransPri).append(")");
                                sbMsg2.append(" pertencente \u00e0 tabela (");
                                sbMsg2.append(nuCfr.toString()).append("-")
                                        .append(tabCalcFreteVO.asString("DESCRCALCFRET"))
                                        .append(")");
                                sbMsg2.append(", com o valor m\u00ednimo de frete R$ ")
                                        .append(BigDecimalUtil.formatCurrency(rotasCalcFreteVO.asBigDecimal("VLRMIN"),
                                                2));
                                sbMsg2.append(" e percentual sobre valor de nota ")
                                        .append(BigDecimalUtil.formatCurrency(BigDecimalUtil.valueOf(percRotaFrete), 2))
                                        .append("%");
                                sbMsg2.append(", em que o valor correto deveria ser R$ ")
                                        .append(BigDecimalUtil.formatCurrency(BigDecimalUtil.valueOf(vlrCalculado2),
                                                2));
                                final Element entityElem3 = new Element("entity");
                                XMLUtils.addContentElement(entityElem3, "MSG", (Object) sbMsg2.toString());
                                XMLUtils.addContentElement(entityElem3, "CHAVECTE", (Object) chaveAcesso);
                                XMLUtils.addContentElement(entityElem3, "NROCTE", (Object) nroCTe);
                                XMLUtils.addContentElement(entityElem3, "CNPJEMISSOR", (Object) cnpjEmitente);
                                XMLUtils.addContentElement(entityElem3, "CNPJDESTINATARIO", (Object) cnpjDestinatario);
                                XMLUtils.addContentElement(entityElem3, "CHAVENFE", (Object) chaveNFe3);
                                XMLUtils.addContentElement(entityElem3, "NUNOTANFE", (Object) nuNota);
                                XMLUtils.addContentElement(entityElem3, "VLRTOTNFE", (Object) vlrNota2);
                                XMLUtils.addContentElement(entityElem3, "VLRTOTCTE",
                                        (Object) BigDecimalUtil.valueOf(vlrCTe));
                                XMLUtils.addContentElement(entityElem3, "VLRPROPFRETENFE",
                                        (Object) BigDecimalUtil.valueOf(vlrProporcionalPorNF2));
                                XMLUtils.addContentElement(entityElem3, "VLRCALCULADO",
                                        (Object) BigDecimalUtil.valueOf(vlrCalculado2));
                                XMLUtils.addContentElement(entityElem3, "VLRLANCMANUAL", (Object) BigDecimal.ZERO);
                                XMLUtils.addContentElement(entityElem3, "USULANCMANUAL", (Object) "");
                                XMLUtils.addContentElement(entityElem3, "VLRDIFERENCA",
                                        (Object) BigDecimalUtil.getRounded(vlrDiff2, 2));
                                XMLUtils.addContentElement(entityElem3, "vlrTotTabelaCteLanc",
                                        (Object) vlrTotTabelaCteLanc);
                                entitiesElem.addContent((Content) entityElem3);
                                temFreteDivergente = true;
                            }
                        }
                    }
                }
                if (!retFreteCombinado && temFreteDivergente) {
                    recallerElem.addContent((Content) entitiesElem);
                    ServiceContext.getCurrent().addClientEvent("me.handz.caller.popup.frete.fora.combinado",
                            recallerElem);
                    throw (ServiceCanceledException) SKError.registry(TSLevel.ERROR, "CORE_E06302",
                            (Throwable) new ServiceCanceledException());
                }
                if (!retFreteCombinado) {
                    for (final Map.Entry<BigDecimal, Double> entry2 : notasComFreteNegociados.entrySet()) {
                        final BigDecimal nunota = entry2.getKey();
                        final double vlrFreteNegociado2 = entry2.getValue();
                        if (notasPelaTabelaTransportadora.get(nunota) == null) {
                            if (notasFretePorChaveNFe.get(nunota) != null) {
                                continue;
                            }
                            final DynamicVO cabNFeVO4 = (DynamicVO) ewf
                                    .findEntityByPrimaryKeyAsVO("CabecalhoNota", new Object[] { nunota });
                            final BigDecimal numNota2 = cabNFeVO4.asBigDecimal("NUMNOTA");
                            final BigDecimal vlrFrete = BigDecimal.valueOf(vlrCTe);
                            final BigDecimal codCliente2 = cabNFeVO4.asBigDecimal("CODPARC");
                            final String chaveNFe4 = cabNFeVO4.asString("CHAVENFE");
                            final BigDecimal vlrNota3 = cabNFeVO4.asBigDecimal("VLRNOTA");
                            boolean isSaveDivergenciaAutomatica3 = false;
                            vlrTotTabelaCteLanc += vlrFrete.doubleValue();
                            if (vlrFrete.doubleValue() > vlrFreteNegociado2) {
                                final BigDecimal vlrDiff3 = BigDecimalUtil
                                        .getRounded(vlrFrete.subtract(BigDecimalUtil.valueOf(vlrFreteNegociado2)), 2);
                                if (vlrToleranciaDiffFreteCalc.doubleValue() > 0.0 && vlrDiff3.doubleValue() > 0.0
                                        && vlrDiff3.doubleValue() <= vlrToleranciaDiffFreteCalc.doubleValue()) {
                                    isSaveDivergenciaAutomatica3 = true;
                                }
                                if (isSaveDivergenciaAutomatica3) {
                                    this.saveFreteDivergente(codUsuLogado, chaveAcesso, BigDecimalUtil.valueOf(nroCTe),
                                            cnpjEmitente, cnpjDestinatario, chaveNFe4, nunota,
                                            BigDecimalUtil.valueOf(vlrCTe), BigDecimal.ZERO, vlrFrete,
                                            BigDecimalUtil.valueOf(vlrFreteNegociado2), vlrDiff3, null);
                                } else {
                                    final DynamicVO clienteVO3 = (DynamicVO) ewf
                                            .findEntityByPrimaryKeyAsVO("Parceiro", new Object[] { codCliente2 });
                                    Collection<DynamicVO> notasFreteNegociados2 = (Collection<DynamicVO>) ewf
                                            .findByDynamicFinderAsVO(new FinderWrapper("AD_TLANCFRENEGNF",
                                                    "this.CODPARCTRANSP = ? AND this.CODPARC = ? AND this.NUNOTA = ?",
                                                    new Object[] { codTranspPri, codCliente2, nunota }));
                                    if (notasFreteNegociados2 == null || notasFreteNegociados2.size() == 0) {
                                        notasFreteNegociados2 = (Collection<DynamicVO>) ewf
                                                .findByDynamicFinderAsVO(new FinderWrapper("AD_TLANCFRENEGNF",
                                                        "this.CODPARCTRANSP = ? AND this.CODPARC = ? AND this.NUNOTA = ?",
                                                        new Object[] { codParcForn, cabNFeVO4.asBigDecimal("CODPARC"),
                                                                nunota }));
                                    }
                                    if (notasFreteNegociados2 == null || notasFreteNegociados2.size() <= 0) {
                                        continue;
                                    }
                                    final DynamicVO notaFreteNegociadoVO = notasFreteNegociados2.iterator().next();
                                    final String strDtNegFrete = TimeUtils
                                            .formataDDMMYYYY(
                                                    (Object) ((notaFreteNegociadoVO.asTimestamp("DHALT") != null)
                                                            ? notaFreteNegociadoVO.asTimestamp("DHALT")
                                                            : notaFreteNegociadoVO.asTimestamp("DHINC")));
                                    final String atendenteTransp = notaFreteNegociadoVO.asString("ATENDENTETRANSP");
                                    final BigDecimal codUsu = (notaFreteNegociadoVO.containsProperty("CODUSUALT")
                                            && notaFreteNegociadoVO.asBigDecimal("CODUSUALT") != null)
                                                    ? notaFreteNegociadoVO.asBigDecimal("CODUSUALT")
                                                    : notaFreteNegociadoVO.asBigDecimal("CODUSUINC");
                                    final DynamicVO usuarioVO = (DynamicVO) ewf
                                            .findEntityByPrimaryKeyAsVO("Usuario", new Object[] { codUsu });
                                    final String nomeUsu = usuarioVO.asString("NOMEUSU");
                                    final String msg4 = String.format(
                                            "O valor do frete cobrado sobre a NFe (%s-%s-%s-%s) no valor de R$ %s , est\u00e1 maior que o valor correto de acordo com o lan\u00e7amento do frete combinado com a transportadora (%s-%s-%s), que foi de R$ %s, negociado no dia %s pelo usu\u00e1rio (%s-%s) com o atendente (%s).",
                                            nunota.toString(), numNota2.toString(), codCliente2.toString(),
                                            clienteVO3.asString("RAZAOSOCIAL"),
                                            BigDecimalUtil.formatCurrency(vlrFrete, 2),
                                            codTranspPri.toString(), razaoTransPri, nomeTransPri,
                                            BigDecimalUtil.formatCurrency(BigDecimalUtil.valueOf(vlrFreteNegociado2),
                                                    2),
                                            strDtNegFrete, codUsu.toString(), nomeUsu, atendenteTransp);
                                    final Element entityElem4 = new Element("entity");
                                    XMLUtils.addContentElement(entityElem4, "MSG", (Object) msg4);
                                    XMLUtils.addContentElement(entityElem4, "CHAVECTE", (Object) chaveAcesso);
                                    XMLUtils.addContentElement(entityElem4, "NROCTE", (Object) nroCTe);
                                    XMLUtils.addContentElement(entityElem4, "CNPJEMISSOR", (Object) cnpjEmitente);
                                    XMLUtils.addContentElement(entityElem4, "CNPJDESTINATARIO",
                                            (Object) cnpjDestinatario);
                                    XMLUtils.addContentElement(entityElem4, "CHAVENFE", (Object) chaveNFe4);
                                    XMLUtils.addContentElement(entityElem4, "NUNOTANFE", (Object) nunota);
                                    XMLUtils.addContentElement(entityElem4, "VLRTOTNFE", (Object) vlrNota3);
                                    XMLUtils.addContentElement(entityElem4, "VLRTOTCTE",
                                            (Object) BigDecimalUtil.valueOf(vlrCTe));
                                    XMLUtils.addContentElement(entityElem4, "VLRPROPFRETENFE",
                                            (Object) BigDecimal.ZERO);
                                    XMLUtils.addContentElement(entityElem4, "VLRCALCULADO", (Object) vlrFrete);
                                    XMLUtils.addContentElement(entityElem4, "VLRLANCMANUAL",
                                            (Object) BigDecimalUtil.valueOf(vlrFreteNegociado2));
                                    XMLUtils.addContentElement(entityElem4, "USULANCMANUAL",
                                            (Object) String.format("%s-%s", codUsu.toString(), nomeUsu));
                                    XMLUtils.addContentElement(entityElem4, "VLRDIFERENCA", (Object) vlrDiff3);
                                    XMLUtils.addContentElement(entityElem4, "vlrTotTabelaCteLanc",
                                            (Object) vlrTotTabelaCteLanc);
                                    entitiesElem.addContent((Content) entityElem4);
                                    temFreteDivergente = true;
                                }
                            } else {
                                ewf.removeByCriteria(new FinderWrapper("AD_FRTDIVENTCTE",
                                        "this.CHAVECTE = ? AND this.CHAVENFE = ? AND this.NUNOTANFE = ?",
                                        new Object[] { chaveAcesso, chaveNFe4, nunota }));
                            }
                        }
                    }
                    if (temFreteDivergente && !retFreteCombinado) {
                        recallerElem.addContent((Content) entitiesElem);
                        ServiceContext.getCurrent().addClientEvent("me.handz.caller.popup.frete.fora.combinado",
                                recallerElem);
                        throw (ServiceCanceledException) SKError.registry(TSLevel.ERROR, "CORE_E06302",
                                (Throwable) new ServiceCanceledException());
                    }
                }
            }
            if (retFreteCombinado && "C".equals(optFreteCombinado)) {
                final JsonArray fretes2 = paramsObj.getAsJsonArray("objFrete");
                for (int j = 0; j < fretes2.size(); ++j) {
                    final JsonElement fretesJsonElem2 = fretes2.get(j);
                    final JsonObject objFreteObj2 = fretesJsonElem2.getAsJsonObject();
                    final String chaveCTeFr = objFreteObj2.get("CHAVECTE").getAsJsonObject().get("$").getAsString();
                    final BigDecimal nroCTeFr = BigDecimalUtil
                            .valueOf(objFreteObj2.get("NROCTE").getAsJsonObject().get("$").getAsString());
                    final String cnpjEmissorFr = objFreteObj2.get("CNPJEMISSOR").getAsJsonObject().get("$")
                            .getAsString();
                    final String cnpjDestinatarioFr = objFreteObj2.get("CNPJDESTINATARIO").getAsJsonObject().get("$")
                            .getAsString();
                    final String chaveNFeFr = objFreteObj2.get("CHAVENFE").getAsJsonObject().get("$").getAsString();
                    final BigDecimal nuNotaNFeFr = BigDecimalUtil
                            .valueOf(objFreteObj2.get("NUNOTANFE").getAsJsonObject().get("$").getAsString());
                    final Collection<PersistentLocalEntity> fretesDiv = (Collection<PersistentLocalEntity>) ewf
                            .findByDynamicFinder(new FinderWrapper("AD_FRTDIVENTCTE",
                                    "this.CHAVECTE = ? AND this.NROCTE = ? AND this.CNPJEMISSOR = ? AND this.CNPJDESTINATARIO = ? AND this.CHAVENFE = ? AND this.NUNOTANFE = ?",
                                    new Object[] { chaveCTeFr, nroCTeFr, cnpjEmissorFr, cnpjDestinatarioFr, chaveNFeFr,
                                            nuNotaNFeFr }));
                    PersistentLocalEntity persistentFr = null;
                    DynamicVO fretesDivergentesVO = null;
                    if (fretesDiv == null || fretesDiv.size() == 0) {
                        fretesDivergentesVO = (DynamicVO) ewf.getDefaultValueObjectInstance("AD_FRTDIVENTCTE");
                    } else {
                        persistentFr = fretesDiv.iterator().next();
                        fretesDivergentesVO = (DynamicVO) persistentFr.getValueObject();
                    }
                    fretesDivergentesVO.setProperty("CHAVECTE", (Object) chaveCTeFr);
                    fretesDivergentesVO.setProperty("NROCTE", (Object) nroCTeFr);
                    fretesDivergentesVO.setProperty("CNPJEMISSOR", (Object) cnpjEmissorFr);
                    fretesDivergentesVO.setProperty("CNPJDESTINATARIO", (Object) cnpjDestinatarioFr);
                    fretesDivergentesVO.setProperty("CHAVENFE", (Object) chaveNFeFr);
                    fretesDivergentesVO.setProperty("NUNOTANFE", (Object) nuNotaNFeFr);
                    fretesDivergentesVO.setProperty("VLRTOTCTE",
                            (Object) objFreteObj2.get("VLRTOTCTE").getAsJsonObject().get("$").getAsBigDecimal());
                    fretesDivergentesVO.setProperty("VLRPROPFRETENFE",
                            (Object) objFreteObj2.get("VLRPROPFRETENFE").getAsJsonObject().get("$").getAsBigDecimal());
                    fretesDivergentesVO.setProperty("VLRCALC",
                            (Object) objFreteObj2.get("VLRCALCULADO").getAsJsonObject().get("$").getAsBigDecimal());
                    fretesDivergentesVO.setProperty("VLRLANCMANUAL",
                            (Object) objFreteObj2.get("VLRLANCMANUAL").getAsJsonObject().get("$").getAsBigDecimal());
                    fretesDivergentesVO.setProperty("VLRDIF",
                            (Object) objFreteObj2.get("VLRDIFERENCA").getAsJsonObject().get("$").getAsBigDecimal());
                    if (persistentFr == null) {
                        fretesDivergentesVO.setProperty("DHINC", (Object) TimeUtils.getNow());
                        fretesDivergentesVO.setProperty("CODUSUINC", (Object) codUsuLogado);
                        ewf.createEntity("AD_FRTDIVENTCTE", (EntityVO) fretesDivergentesVO);
                    } else {
                        fretesDivergentesVO.setProperty("DHALT", (Object) TimeUtils.getNow());
                        fretesDivergentesVO.setProperty("CODUSUALT", (Object) codUsuLogado);
                        persistentFr.setValueObject((EntityVO) fretesDivergentesVO);
                    }
                }
            }
            final Element entitiesElem2 = new Element("entities");
            final Collection<DynamicVO> fretesDivergentes = (Collection<DynamicVO>) ewf.findByDynamicFinderAsVO(
                    new FinderWrapper("AD_FRTDIVENTCTE", "this.CHAVECTE = ?", new Object[] { chaveAcesso }));
            BigDecimal difCobradaAmaior = BigDecimal.ZERO;
            for (final DynamicVO fretesDivergentesVO2 : fretesDivergentes) {
                difCobradaAmaior = difCobradaAmaior.add(fretesDivergentesVO2.asBigDecimal("VLRDIF"));
            }
            final BigDecimal codPagCobFrete = transportadoraPrincipalVO.asBigDecimalOrZero("AD_PAGCOBFRETE");
            final DynamicVO tipNegVO = ComercialUtils.getTipoNegociacao(codPagCobFrete);
            final FinderWrapper finderParcelaPagamento = new FinderWrapper("ParcelaPagamento", "this.CODTIPVENDA = ?",
                    new Object[] { codPagCobFrete });
            finderParcelaPagamento.setOrderBy("this.SEQUENCIA");
            finderParcelaPagamento.setMaxResults(1);
            final Collection<DynamicVO> parcelaPagamento = (Collection<DynamicVO>) ewf
                    .findByDynamicFinderAsVO(finderParcelaPagamento);
            if (parcelaPagamento == null || parcelaPagamento.size() == 0) {
                throw new Exception(
                        String.format("Parcela Pagamento n\u00e3o encontrado para o Tipo de Negocia\u00e7\u00e3o %s",
                                codPagCobFrete.toString()));
            }
            final DynamicVO parcelaPagamentoVO = parcelaPagamento.iterator().next();
            final int prazoCobrancaFrete = parcelaPagamentoVO.asInt("PRAZO");
            final Timestamp dtMinVencFatCTe = TimeUtils
                    .dataAddDay(TimeUtils.clearTime(portalImportacaoVO.asTimestamp("DHEMISS")), prazoCobrancaFrete);
            final Element entity = new Element("entity");
            XMLUtils.addContentElement(entity, "CHAVEACESSO", (Object) chaveAcesso);
            XMLUtils.addContentElement(entity, "NOMEFANTEMIT", (Object) xNome);
            XMLUtils.addContentElement(entity, "RAZAOEMIT", (Object) xNome);
            XMLUtils.addContentElement(entity, "CNPJEMIT", (Object) cnpjEmitente);
            XMLUtils.addContentElement(entity, "QTDVOL", (Object) BigDecimal.ZERO);
            XMLUtils.addContentElement(entity, "NATOP", (Object) natOp);
            XMLUtils.addContentElement(entity, "CFOP", (Object) cfop.toString());
            XMLUtils.addContentElement(entity, "CODEMP", (Object) codEmp);
            XMLUtils.addContentElement(entity, "NUMNOTA", (Object) nroCTe);
            XMLUtils.addContentElement(entity, "SITUACAO", (Object) strSituacaoCTe);
            XMLUtils.addContentElement(entity, "NUARQUIVO", (Object) portalImportacaoVO.asBigDecimal("NUARQUIVO"));
            XMLUtils.addContentElement(entity, "CODPARC", (Object) codTranspPri);
            XMLUtils.addContentElement(entity, "VLRFRETEAMAIOR", (Object) difCobradaAmaior);
            XMLUtils.addContentElement(entity, "VLRCTE", (Object) BigDecimalUtil.valueOf(vlrCTe));
            XMLUtils.addContentElement(entity, "VLRTOTTABCTELANC",
                    (Object) BigDecimalUtil.getRounded(vlrTotTabelaCteLanc, 2));
            XMLUtils.addContentElement(entity, "DHEMISS",
                    (Object) TimeUtils.formataDDMMYYYYHHMMSS((Object) portalImportacaoVO.asTimestamp("DHEMISS")));
            XMLUtils.addContentElement(entity, "PRAZOPGTOFORN",
                    (Object) String.format("%s - %s", codPagCobFrete, tipNegVO.asString("DESCRTIPVENDA")));
            XMLUtils.addContentElement(entity, "DTMINVENCFATCTE",
                    (Object) TimeUtils.formataDDMMYYYY((Object) dtMinVencFatCTe));
            entitiesElem2.addContent((Content) entity);
            ctx.getBodyElement().addContent((Content) entitiesElem2);

    }

    private void saveFreteDivergente(final BigDecimal codUsuLogado, final String chaveCTeFr, final BigDecimal nroCTeFr,

            final String cnpjEmissorFr, final String cnpjDestinatarioFr, final String chaveNFeFr,
            final BigDecimal nuNotaNFeFr, final BigDecimal vlrTotCTe, final BigDecimal vlrPropFreteNFe,
            final BigDecimal vlrCalc, final BigDecimal vlrLancManual, final BigDecimal vlrDiff,
            final String usuLancManual) throws Exception {

        JapeSession.SessionHandle hnd = null;
        EntityFacade ewf = null;

        try {

            hnd = JapeSession.open();
            ewf = EntityFacadeFactory.getDWFFacade();

            final Collection<PersistentLocalEntity> fretesDiv = (Collection<PersistentLocalEntity>) ewf
                    .findByDynamicFinder(new FinderWrapper("AD_FRTDIVENTCTE",
                            "this.CHAVECTE = ? AND this.NROCTE = ? AND this.CNPJEMISSOR = ? AND this.CNPJDESTINATARIO = ? AND this.CHAVENFE = ? AND this.NUNOTANFE = ?",
                            new Object[] { chaveCTeFr, nroCTeFr, cnpjEmissorFr, cnpjDestinatarioFr, chaveNFeFr,
                                    nuNotaNFeFr }));
            PersistentLocalEntity persistentFr = null;
            DynamicVO fretesDivergentesVO = null;
            if (fretesDiv == null || fretesDiv.size() == 0) {
                fretesDivergentesVO = (DynamicVO) ewf.getDefaultValueObjectInstance("AD_FRTDIVENTCTE");
            } else {
                persistentFr = fretesDiv.iterator().next();
                fretesDivergentesVO = (DynamicVO) persistentFr.getValueObject();
            }
            fretesDivergentesVO.setProperty("CHAVECTE", (Object) chaveCTeFr);
            fretesDivergentesVO.setProperty("NROCTE", (Object) nroCTeFr);
            fretesDivergentesVO.setProperty("CNPJEMISSOR", (Object) cnpjEmissorFr);
            fretesDivergentesVO.setProperty("CNPJDESTINATARIO", (Object) cnpjDestinatarioFr);
            fretesDivergentesVO.setProperty("CHAVENFE", (Object) chaveNFeFr);
            fretesDivergentesVO.setProperty("NUNOTANFE", (Object) nuNotaNFeFr);
            fretesDivergentesVO.setProperty("VLRTOTCTE", (Object) vlrTotCTe);
            fretesDivergentesVO.setProperty("VLRPROPFRETENFE", (Object) vlrPropFreteNFe);
            fretesDivergentesVO.setProperty("VLRCALC", (Object) vlrCalc);
            fretesDivergentesVO.setProperty("VLRLANCMANUAL", (Object) vlrLancManual);
            fretesDivergentesVO.setProperty("VLRDIF", (Object) vlrDiff);
            if (persistentFr == null) {
                fretesDivergentesVO.setProperty("DHINC", (Object) TimeUtils.getNow());
                fretesDivergentesVO.setProperty("CODUSUINC", (Object) codUsuLogado);
                ewf.createEntity("AD_FRTDIVENTCTE", (EntityVO) fretesDivergentesVO);
            } else {
                fretesDivergentesVO.setProperty("DHALT", (Object) TimeUtils.getNow());
                fretesDivergentesVO.setProperty("CODUSUALT", (Object) codUsuLogado);
                persistentFr.setValueObject((EntityVO) fretesDivergentesVO);
            }

        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }

    }

    public void finalizarLeituraChaveCTe(final ServiceContext ctx) throws Exception {

        try {

            final Timestamp today = TimeUtils.clearTime(TimeUtils.getNow());
            final EntityFacade ewf = EntityFacadeFactory.getDWFFacade();
            final JsonObject requestBody = ctx.getJsonRequestBody();
            final JsonObject paramsObj = JsonUtils.getJsonObject(requestBody, "params");
            final Timestamp dtEmissao = JsonUtils.getTimestamp(paramsObj, "dtEmissao");
            final int diffDays = TimeUtils.getDifference(today, TimeUtils.clearTime(dtEmissao), false);
            if (diffDays < 0) {
                throw new Exception("Data de Emiss\u00e3o n\u00e3o pode ser maior que hoje!");
            }
            if (diffDays > 60) {
                throw new Exception(String.format("Data de Emiss\u00e3o n\u00e3o pode ser menor que %s",
                        TimeUtils.formataDDMMYYYY((Object) TimeUtils.dataAddDay(today, -60))));
            }
            final Timestamp dtVencimento = JsonUtils.getTimestamp(paramsObj, "dtVencimento");
            final Timestamp minDtVenc = JsonUtils.getTimestamp(paramsObj, "minDtVenc");
            final int diffDaysVenc = TimeUtils.getDifference(TimeUtils.clearTime(dtVencimento), today, false);
            if (diffDaysVenc < 0) {
                throw new Exception("Data de Vencimento n\u00e3o pode ser menor que hoje!");
            }
            if (diffDaysVenc > 90) {
                throw new Exception(String.format("Data de Vencimento n\u00e3o pode ser maior que %s",
                        TimeUtils.formataDDMMYYYY((Object) TimeUtils.dataAddDay(today, 90))));
            }
            final String nroFatura = JsonUtils.getString(paramsObj, "nroFatura");
            final BigDecimal codBco = JsonUtils.getBigDecimal(paramsObj, "codBco");
            final BigDecimal difCobMaior = JsonUtils.getBigDecimalOrZero(paramsObj, "difCobMaior");
            final BigDecimal vlrFatura = BigDecimalUtil.getRounded(JsonUtils.getBigDecimal(paramsObj, "vlrFatura"), 2);
            final BigDecimal vlrLimiteFatura = BigDecimalUtil
                    .getRounded(JsonUtils.getBigDecimal(paramsObj, "vlrLimiteFatura"), 2);
            final BigDecimal desconto = JsonUtils.getBigDecimalOrZero(paramsObj, "desconto");
            final BigDecimal codTranspPri = JsonUtils.getBigDecimal(paramsObj, "codTranspPri");
            final String codBarras = JsonUtils.getString(paramsObj, "codBarras");
            final String linhaDigitavel = JsonUtils.getString(paramsObj, "linhaDigitavel");
            final BigDecimal vlrTotalCteLancado = JsonUtils.getBigDecimal(paramsObj, "vlrTotalCteLancado");
            final String obsFat = JsonUtils.getString(paramsObj, "obsFat");
            if (vlrFatura.doubleValue() - desconto.doubleValue() > vlrLimiteFatura.doubleValue()) {
                throw new Exception("Valor da Fatura n\u00e3o pode ser maior que Diferen\u00e7as Cobradas a Maior");
            }
            final BigDecimal codUsuLogado = AuthenticationInfo.getCurrent().getUserID();
            final DynamicVO transportadoraPrincipalVO = (DynamicVO) ewf.findEntityByPrimaryKeyAsVO("Parceiro",
                    new Object[] { codTranspPri });
            final String nuArquivos = JsonUtils.getString(paramsObj, "nuArquivos");
            final String[] nuArquivosSplit = nuArquivos.trim().replaceAll("\\s+", "").split(",");
            String whereXmlCte = "this.NUARQUIVO IN(";
            boolean virgula = false;
            String[] array;
            for (int length = (array = nuArquivosSplit).length, i = 0; i < length; ++i) {
                final String strNuArquivo = array[i];
                if (virgula) {
                    whereXmlCte = String.valueOf(whereXmlCte) + ", ";
                }
                whereXmlCte = String.valueOf(whereXmlCte) + strNuArquivo.trim();
                virgula = true;
            }
            whereXmlCte = String.valueOf(whereXmlCte) + ")";
            final FinderWrapper finderXmlCTes = new FinderWrapper("ImportacaoXMLNotas", whereXmlCte);
            finderXmlCTes.setOrderBy("this.NUARQUIVO");
            finderXmlCTes.setMaxResults(-1);
            final Collection<PersistentLocalEntity> xmlCTes = (Collection<PersistentLocalEntity>) ewf
                    .findByDynamicFinder(finderXmlCTes);
            if (xmlCTes == null || xmlCTes.size() == 0) {
                throw new Exception(String.format(
                        "Arquivos de importa\u00e7\u00e3o Nro(s)(%s), n\u00e3o encontrado(s) no Portal de Importa\u00e7\u00e3o XML",
                        nuArquivos));
            }
            final BigDecimal codPagCobFrete = transportadoraPrincipalVO.asBigDecimalOrZero("AD_PAGCOBFRETE");
            if (codPagCobFrete.intValue() == 0) {
                throw new Exception(
                        "A transportadora principal vinculada ao transporte do CTE ou a transportadora do CTE n\u00e3o possuem prazo de pagamento de fatura de frete em seu cadastro. Informe ao Departamento de Cadastro de Transportes para que efetue a inclus\u00e3o do prazo de pagamento no transporte do frete para que seja poss\u00edvel prosseguir!");
            }
            final DynamicVO tipNegVO = ComercialUtils.getTipoNegociacao(codPagCobFrete);
            final boolean isPagtoAvista = tipNegVO.asString("SUBTIPOVENDA").equals("1");
            if (!isPagtoAvista) {
                if (StringUtils.getEmptyAsNull(codBarras) == null) {
                    throw new Exception("Preencha o campo C\u00f3digo de Barras");
                }
                if (StringUtils.getEmptyAsNull(linhaDigitavel) == null) {
                    throw new Exception("Preencha o campo Linha Digit\u00e1vel");
                }
                final FinderWrapper finderParcelaPagamento = new FinderWrapper("ParcelaPagamento",
                        "this.CODTIPVENDA = ?",
                        new Object[] { codPagCobFrete });
                finderParcelaPagamento.setOrderBy("this.SEQUENCIA");
                finderParcelaPagamento.setMaxResults(1);
                final Collection<DynamicVO> parcelaPagamento = (Collection<DynamicVO>) ewf
                        .findByDynamicFinderAsVO(finderParcelaPagamento);
                if (parcelaPagamento == null || parcelaPagamento.size() == 0) {
                    throw new Exception(
                            String.format(
                                    "Parcela Pagamento n\u00e3o encontrado para o Tipo de Negocia\u00e7\u00e3o %s",
                                    codPagCobFrete.toString()));
                }
                final DynamicVO parcelaPagamentoVO = parcelaPagamento.iterator().next();
                final int prazoCobrancaFrete = parcelaPagamentoVO.asInt("PRAZO");
                Timestamp maxDhEmissCTe = null;
                for (final PersistentLocalEntity xmlCTe : xmlCTes) {
                    final DynamicVO xmlCTeVO = (DynamicVO) xmlCTe.getValueObject();
                    final Timestamp dhEmissCTe = TimeUtils.clearTime(xmlCTeVO.asTimestamp("DHEMISS"));
                    if (maxDhEmissCTe == null || dhEmissCTe.after(maxDhEmissCTe)) {
                        maxDhEmissCTe = dhEmissCTe;
                    }
                }
                final int diff = TimeUtils.getDifference(TimeUtils.clearTime(dtVencimento), maxDhEmissCTe, false);
                if (diff < prazoCobrancaFrete) {
                    final String strMaxDHEmiss = StringUtils.formatTimestamp(maxDhEmissCTe, "dd/MM/yyyy");
                    final String strDiff = String.valueOf(diff);
                    final String strPagCobFrete = String.valueOf(prazoCobrancaFrete);
                    final String strDtVenc = StringUtils.formatTimestamp(minDtVenc, "dd/MM/yyyy");
                    final String msg = String.format(
                            "O prazo de vencimento da fatura entre a data de emiss\u00e3o do maior CTe (%s) e o vencimento \u00e9 de %s dia(s), enquanto que o prazo de pagamento cadastrado na transportadora \u00e9 de %s dia(s), n\u00e3o sendo poss\u00edvel prosseguir. \nEntre em contato com a transportadora para emiss\u00e3o da fatura com o prazo de vencimento correto que deve ser a partir da data (%s).",
                            strMaxDHEmiss, strDiff, strPagCobFrete, strDtVenc);
                    throw new Exception(msg);
                }
                final int linhaLength = linhaDigitavel.length();
                String campoDivergente = null;
                try {
                    final int codBcoLinha = Integer.valueOf(linhaDigitavel.substring(0, 3));
                    final BigDecimal valorBoleto = BigDecimalUtil
                            .getRounded(StringUtils.convertToBigDecimal(linhaDigitavel.substring(37, linhaLength))
                                    .divide(BigDecimalUtil.CEM_VALUE), 2);
                    final int diasCalcLinhaDigitavel = Integer.valueOf(linhaDigitavel.substring(33, 37));
                    final Timestamp dtVencLinhaDigitavel = TimeUtils.dataAddDay(TimeUtils.buildData(7, 9, 1997),
                            diasCalcLinhaDigitavel);
                    if (codBco.intValue() != codBcoLinha) {
                        campoDivergente = "Banco";
                    }
                    if (campoDivergente == null && dtVencimento.getTime() != dtVencLinhaDigitavel.getTime()) {
                        campoDivergente = "Vencimento";
                    }
                    if (campoDivergente == null && vlrFatura.compareTo(valorBoleto) != 0) {
                        campoDivergente = "Valor";
                    }
                } catch (Exception e) {
                    throw new Exception("Erro inesperado com a Linha Digit\u00e1vel, verifique se est\u00e1 correta!");
                }
                if (campoDivergente != null) {
                    throw new Exception(String.format(
                            "O %s lan\u00e7ado na fatura, est\u00e1 em desacordo com os dados da linha digit\u00e1vel.Verifique se a informa\u00e7\u00e3o lan\u00e7ada esta correta ou se a linha digit\u00e1vel informada esta de acordo com a fatura lan\u00e7ada.",
                            campoDivergente));
                }
            }
            for (final PersistentLocalEntity xmlCTe2 : xmlCTes) {
                final DynamicVO xmlCTeVO2 = (DynamicVO) xmlCTe2.getValueObject();
                final BigDecimal nuArq = xmlCTeVO2.asBigDecimal("NUARQUIVO");
                final Collection<PersistentLocalEntity> faturasLanc = (Collection<PersistentLocalEntity>) ewf
                        .findByDynamicFinder(
                                new FinderWrapper("AD_FATFRETELANC", "this.NUARQUIVO = ?", new Object[] { nuArq }));
                PersistentLocalEntity faturas = null;
                DynamicVO faturaVO = null;
                if (faturasLanc == null || faturasLanc.size() == 0) {
                    faturaVO = (DynamicVO) ewf.getDefaultValueObjectInstance("AD_FATFRETELANC");
                    faturaVO.setProperty("NUARQUIVO", (Object) xmlCTeVO2.asBigDecimal("NUARQUIVO"));
                } else {
                    faturas = faturasLanc.iterator().next();
                    faturaVO = (DynamicVO) faturas.getValueObject();
                }
                faturaVO.setProperty("CHAVECTE", (Object) xmlCTeVO2.asString("CHAVEACESSO"));
                faturaVO.setProperty("DTEMISS", (Object) dtEmissao);
                faturaVO.setProperty("DTVENC", (Object) dtVencimento);
                faturaVO.setProperty("NROFAT", (Object) nroFatura);
                faturaVO.setProperty("CODBCO", (Object) codBco);
                faturaVO.setProperty("DIFCOBMAIOR", (Object) difCobMaior);
                faturaVO.setProperty("VLRFAT", (Object) vlrFatura);
                faturaVO.setProperty("DESCONTO", (Object) BigDecimalUtil.getRounded(desconto, 2));
                faturaVO.setProperty("CODBARRA", (Object) codBarras);
                faturaVO.setProperty("LINHADIGITAVEL", (Object) linhaDigitavel);
                faturaVO.setProperty("VLRTOTALCTE", (Object) vlrTotalCteLancado);

                if (StringUtils.getEmptyAsNull(obsFat) != null && obsFat.length() > 0) {
                    faturaVO.setProperty("OBSFAT", (Object) obsFat.toUpperCase().toCharArray());
                } else {
                    faturaVO.setProperty("OBSFAT", (Object) null);
                }
                if (faturas != null) {

                    faturaVO.setProperty("DHALT", (Object) TimeUtils.getNow());
                    faturaVO.setProperty("CODUSUALT", (Object) codUsuLogado);
                    faturas.setValueObject((EntityVO) faturaVO);

                } else {

                    faturaVO.setProperty("DHINC", (Object) TimeUtils.getNow());
                    faturaVO.setProperty("CODUSUINC", (Object) codUsuLogado);

                    ewf.createEntity("AD_FATFRETELANC", (EntityVO) faturaVO);

                }

                try {

                    xmlCTeVO2.setProperty("CODTIPVENDA", (Object) codPagCobFrete);
                    xmlCTe2.setValueObject((EntityVO) xmlCTeVO2);

                } catch (Exception ex) {
                    RegistrarLog.gravar_erro(ex);
                }
            }

        } catch ( Exception e) {
            RegistrarLog.gravar_erro(e);
            throw new MGEModelException(e);
        }
    }

    public void downloadXML(final ServiceContext ctx) throws Exception {

        final EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        final Element param = XMLUtils.getRequiredChild(ctx.getRequestBody(), "params");
        final List<Element> arquivosElem = (List<Element>) param.getChildren("nuArquivos");
        final Map<String, byte[]> entriesNamesAndContents = new LinkedHashMap<String, byte[]>();
        for (final Element arquivoElem : arquivosElem) {
            final BigDecimal nuArquivo = XMLUtils.getAttributeAsBigDecimal(arquivoElem, "NUARQUIVO");
            DynamicVO xmlNotasVO = null;
            try {
                xmlNotasVO = (DynamicVO) dwfEntityFacade.findEntityByPrimaryKeyAsVO("ImportacaoXMLNotas",
                        new Object[] { nuArquivo });
            } catch (Exception e) {
                throw new Exception("Arquivo XML n\u00e3o encontrado!");
            }
            if (xmlNotasVO.asClob("XML") == null
                    || StringUtils.getEmptyAsNull((Object) xmlNotasVO.asClob("XML")) == null) {
                throw new Exception("Arquivo XML n\u00e3o encontrado!");
            }
            String version = System.getProperty("java.version");
            if (version.startsWith("1.")) {
                version = version.substring(2, 3);
            }
            final TransformerFactory transformerFactory = TransformerFactory.newInstance();
            final Transformer transformer = transformerFactory.newTransformer();
            transformer.setOutputProperty("indent", "yes");
            final StringWriter stringWriter = new StringWriter();
            final StreamResult xmlOutput = new StreamResult(stringWriter);
            final Source xmlInput = new StreamSource(new StringReader(new String(xmlNotasVO.asClob("XML"))));
            transformer.transform(xmlInput, xmlOutput);
            final String strXML = xmlOutput.getWriter().toString();
            final String chaveAcesso = xmlNotasVO.asString("CHAVEACESSO");
            entriesNamesAndContents.put(String.valueOf(chaveAcesso) + ".xml", strXML.getBytes());
        }
        final String chaveSessao = "DownloadXMLCTe" + UIDGenerator.getNextID();
        final byte[] conteudoXml = ZipUtils.zip((Map) entriesNamesAndContents);
        final SessionFile sessionFile = SessionFile.createSessionFile("ArquivosXMLCTe.zip", "application/zip",
                conteudoXml);
        final HttpSession session = MGESession.getSessaoPai(ctx.getHttpRequest().getSession());
        session.setAttribute(chaveSessao, (Object) sessionFile);
        XMLUtils.addCDATAContentElement(ctx.getBodyElement(), "chave", chaveSessao);

    }

    public void visualizarDadosXML(final ServiceContext ctx) throws Exception {

        final Element param = XMLUtils.getRequiredChild(ctx.getRequestBody(), "params");
        final BigDecimal nuArquivo = XMLUtils.getRequiredAttributeAsBigDecimal(param, "nuArquivo");
        final EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        DynamicVO xmlCTeVO = null;
        try {
            xmlCTeVO = (DynamicVO) dwfEntityFacade.findEntityByPrimaryKeyAsVO("ImportacaoXMLNotas",
                    new Object[] { nuArquivo });
        } catch (Exception e) {
            throw new Exception("Arquivo XML n\u00e3o encontrado!");
        }
        if (xmlCTeVO.asClob("XML") == null || StringUtils.getEmptyAsNull((Object) xmlCTeVO.asClob("XML")) == null) {
            throw new Exception("XML n\u00e3o encontrado para este arquivo");
        }
        final char[] xml = (char[]) xmlCTeVO.getProperty("XML");
        final InputSource input = new InputSource(new CharArrayReader(xml));
        final SAXBuilder sax = new SAXBuilder();
        final Element root = sax.build(input).detachRootElement();
        final Element infCte = XMLUtils.SimpleXPath.selectSingleNode(root, ".//infCte");
        final Element emitElem = XMLUtils.SimpleXPath.selectSingleNode(root, ".//emit");
        final Element destElem = XMLUtils.SimpleXPath.selectSingleNode(root, ".//dest");
        final Element tomadorElem = XMLUtils.SimpleXPath.selectSingleNode(root, ".//rem");
        final Element complElem = XMLUtils.SimpleXPath.selectSingleNode(root, ".//compl");
        final Element impElem = XMLUtils.SimpleXPath.selectSingleNode(root, ".//imp");
        final Element recordsElement = new Element("records");
        final Element geralElement = new Element("geral");
        XMLUtils.addCDATAContentElement(geralElement, "CHAVECTE", xmlCTeVO.asString("CHAVEACESSO"));
        XMLUtils.addCDATAContentElement(geralElement, "DHEMISS",
                StringUtils.formatTimestamp(xmlCTeVO.asTimestamp("DHEMISS"), "dd/MM/yyyy HH:mm:ss"));
        XMLUtils.addCDATAContentElement(geralElement, "DHIMPORT",
                StringUtils.formatTimestamp(xmlCTeVO.asTimestamp("DHIMPORT"), "dd/MM/yyyy HH:mm:ss"));
        XMLUtils.addCDATAContentElement(geralElement, "VLRCTE", (Object) xmlCTeVO.asBigDecimal("VLRNOTA"));
        BigDecimal vlrTotCarga = BigDecimal.ZERO;
        final Element infoCargaElement = new Element("infoCarga");
        final Element infoCargaEntitiesElement = new Element("entities");
        if (XMLUtils.SimpleXPath.selectSingleNode(infCte, "//infCTeNorm//infCarga") != null) {
            final Element infCargaElem = XMLUtils.SimpleXPath.selectSingleNode(infCte, "//infCTeNorm//infCarga");
            vlrTotCarga = BigDecimalUtil
                    .getValueOrZero(XMLUtils.getContentAsBigDecimal(infCargaElem.getChild("vCargaAverb")));
            final List<Element> infQElements = (List<Element>) infCargaElem.getChildren("infQ");
            for (final Element infQElement : infQElements) {
                final Element entity = new Element("entity");
                XMLUtils.addAttributeElement(entity, "UNDCARGA",
                        (Object) XMLUtils.getContentAsString(infQElement.getChild("cUnid")));
                XMLUtils.addAttributeElement(entity, "MEDCARGA",
                        (Object) XMLUtils.getContentAsString(infQElement.getChild("tpMed")));
                XMLUtils.addAttributeElement(entity, "QTDCARGA",
                        (Object) XMLUtils.getContentAsString(infQElement.getChild("qCarga")));
                infoCargaEntitiesElement.addContent((Content) entity);
            }
        }
        infoCargaElement.addContent((Content) infoCargaEntitiesElement);
        XMLUtils.addCDATAContentElement(geralElement, "VLRTOTCARGA", (Object) vlrTotCarga);
        final Element vPrestElement = new Element("vPrest");
        final Element vPrestEntitiesElement = new Element("entities");
        final Element vPrestElem = XMLUtils.SimpleXPath.selectSingleNode(root, ".//vPrest");
        if (vPrestElem != null) {
            final List<Element> compElements = (List<Element>) vPrestElem.getChildren("Comp");
            for (final Element compElement : compElements) {
                final Element entity2 = new Element("entity");
                XMLUtils.addAttributeElement(entity2, "NOME",
                        (Object) XMLUtils.getContentAsString(compElement.getChild("xNome")));
                XMLUtils.addAttributeElement(entity2, "COMP",
                        (Object) XMLUtils.getContentAsBigDecimal(compElement.getChild("vComp")));
                vPrestEntitiesElement.addContent((Content) entity2);
            }
        }
        vPrestElement.addContent((Content) vPrestEntitiesElement);
        final Element impostosElement = new Element("impostos");
        if (impElem != null) {
            final Element icmsElem = new Element("icms");
            String cstIcms = "";
            BigDecimal baseIcms = BigDecimal.ZERO;
            BigDecimal aliqIcms = BigDecimal.ZERO;
            BigDecimal vlrIcms = BigDecimal.ZERO;
            final Element icmsElement = XMLUtils.SimpleXPath.selectSingleNode(impElem, ".//ICMS");
            if (icmsElement != null) {
                Element icmsTagElem = null;
                if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS00") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS00");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS10") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS10");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMSPart") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMSPart");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS20") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS20");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS30") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS30");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS40") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS00");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS51") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS51");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS60") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS60");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS70") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS70");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS90") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS90");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS101") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS101");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS102") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS00");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS201") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS201");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS202") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS202");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS203") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS203");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS500") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS500");
                } else if (XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS900") != null) {
                    icmsTagElem = XMLUtils.SimpleXPath.selectSingleNode(icmsElement, ".//ICMS900");
                }
                if (icmsTagElem != null) {
                    cstIcms = XMLUtils.getContentAsString(icmsTagElem.getChild("CST"));
                    baseIcms = BigDecimalUtil
                            .getValueOrZero(XMLUtils.getContentAsBigDecimal(icmsTagElem.getChild("vBC")));
                    aliqIcms = BigDecimalUtil
                            .getValueOrZero(XMLUtils.getContentAsBigDecimal(icmsTagElem.getChild("pICMS")));
                    vlrIcms = BigDecimalUtil
                            .getValueOrZero(XMLUtils.getContentAsBigDecimal(icmsTagElem.getChild("vICMS")));
                    XMLUtils.addCDATAContentElement(icmsElem, "CST", cstIcms);
                    XMLUtils.addCDATAContentElement(icmsElem, "BASEICMS", (Object) baseIcms);
                    XMLUtils.addCDATAContentElement(icmsElem, "ALIQICMS", (Object) aliqIcms);
                    XMLUtils.addCDATAContentElement(icmsElem, "VLRICMS", (Object) vlrIcms);
                    XMLUtils.addCDATAContentElement(icmsElem, "TOTIMP", (Object) BigDecimalUtil
                            .getValueOrZero(XMLUtils.getContentAsBigDecimal(impElem.getChild("vTotTrib"))));
                    impostosElement.addContent((Content) icmsElem);
                }
            }
        }
        String obs = XMLUtils.getContentAsString(complElem.getChild("xObs"));
        if (XMLUtils.SimpleXPath.selectSingleNode(complElem, "//ObsCont") != null) {
            final List<Element> obsCountElements = (List<Element>) complElem.getChildren("ObsCont");
            for (final Element obsCountElement : obsCountElements) {
                obs = String.valueOf(obs) + " " + XMLUtils.getContentAsString(obsCountElement.getChild("xTexto"));
            }
        }
        final Element xObsElem = new Element("obsElem");
        XMLUtils.addCDATAContentElement(xObsElem, "obs", obs);
        final Element emitElement = (Element) emitElem.clone();
        emitElement.detach();
        recordsElement.addContent((Content) emitElement);
        final Element destElement = (Element) destElem.clone();
        destElement.detach();
        recordsElement.addContent((Content) destElement);
        final Element tomadorElement = (Element) tomadorElem.clone();
        tomadorElement.detach();
        recordsElement.addContent((Content) tomadorElement);
        recordsElement.addContent((Content) geralElement);
        recordsElement.addContent((Content) infoCargaElement);
        recordsElement.addContent((Content) vPrestElement);
        recordsElement.addContent((Content) impostosElement);
        recordsElement.addContent((Content) xObsElem);
        ctx.getBodyElement().addContent((Content) recordsElement);

    }

    public void ocorrenciasDeTransporte(final ServiceContext ctx) throws Exception {

        final EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        final JsonObject requestBody = ctx.getJsonRequestBody();
        final JsonObject paramsObj = JsonUtils.getJsonObject(requestBody, "params");
        final Timestamp dataOcorrencia = JsonUtils.getTimestamp(paramsObj, "dataOcorrencia");
        final String descricaoOcorrencia = JsonUtils.getString(paramsObj, "descricaoOcorrencia").toUpperCase();
        final String nomeAtendente = JsonUtils.getString(paramsObj, "nomeAtendente");
        final JsonObject recebidosObj = JsonUtils.getJsonObject(paramsObj, "recebidos");
        final JsonArray recebidos = recebidosObj.getAsJsonArray("recebidos");
        for (int i = 0; i < recebidos.size(); ++i) {
            final JsonElement recebidosJsonElem = recebidos.get(i);
            final JsonObject recebidoObj = recebidosJsonElem.getAsJsonObject();
            final String chaveCTe = JsonUtils.getString(recebidoObj, "chaveCTe");
            final String codEmp = JsonUtils.getString(recebidoObj, "codEmp");
            final FinderWrapper finderCte = new FinderWrapper("CabecalhoNota", "this.CODEMP = ? AND this.CHAVECTE = ?",
                    new Object[] { codEmp, chaveCTe });
            finderCte.setOrderBy("this.NUNOTA DESC");
            finderCte.setMaxResults(1);
            final Collection<DynamicVO> ctes = (Collection<DynamicVO>) dwfEntityFacade
                    .findByDynamicFinderAsVO(finderCte);
            BigDecimal nuNota = null;
            if (ctes != null && ctes.size() > 0) {
                nuNota = ctes.iterator().next().asBigDecimal("NUNOTA");
            }
            final DynamicVO ocorrenciasVO = (DynamicVO) dwfEntityFacade
                    .getDefaultValueObjectInstance("AD_OCORTRANSPSC");
            ocorrenciasVO.setProperty("CHAVECTE", (Object) chaveCTe);
            ocorrenciasVO.setProperty("NUNOTA", (Object) nuNota);
            ocorrenciasVO.setProperty("DTOCOR", (Object) dataOcorrencia);
            ocorrenciasVO.setProperty("DESCROCOR", (Object) descricaoOcorrencia.toCharArray());
            ocorrenciasVO.setProperty("NOMEATENDENTE", (Object) nomeAtendente);
            ocorrenciasVO.setProperty("CODUSU", (Object) AuthenticationInfo.getCurrent().getUserID());
            ocorrenciasVO.setProperty("DHALTER", (Object) TimeUtils.getNow());
            dwfEntityFacade.createEntity("AD_OCORTRANSPSC", (EntityVO) ocorrenciasVO);

        }
    }

    private void resolveConfiguracaoPortalImportacaoXML() throws Exception {

        JapeSession.SessionHandle hnd = null;

        try {

            hnd = JapeSession.open();

            final DynamicVO confVO = (DynamicVO) this.dwfEntityFacade.findEntityByPrimaryKeyAsVO("ConfiguracaoRecurso",
                    new Object[] { "br.com.sankhya.cac.ImportacaoXMLNota.config", "T", BigDecimal.ZERO });
            if (confVO != null) {
                final Document doc = XMLUtils
                        .buildDocumentFromString(new String((char[]) confVO.getProperty("CONFIG")));
                final Element config = doc.detachRootElement();
                if (config != null) {
                    try {
                        this.codTipOperCTeTerceiro = XMLUtils.getContentChildAsBigDecimal(config, "codTipOpCte");
                    } catch (IllegalArgumentException ex) {
                    }
                }
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }
    }

    private Boolean getPreferenciasDFe(final String atributo) throws Exception {

        JapeSession.SessionHandle hnd = null;
        boolean pref = false;

        try {
            hnd = JapeSession.open();
            final BigDecimal userID = AuthenticationInfo.getCurrent().getUserID();
            final String config = NativeSql.getString("CONFIG", "TSICFG",
                    " CHAVE = 'br.com.sankhya.cac.ImportacaoXMLNota.preferenciasDFe.config' AND CODUSU = ?",
                    new Object[] { userID });
            if (!StringUtils.isEmpty(config)) {
                final Element preferenciasDFe = XMLUtils.getChild(XMLUtils.stringToElement(config), "preferenciasDFe");
                if (preferenciasDFe != null) {
                    pref = XMLUtils.getAttributeAsBoolean(preferenciasDFe, atributo);
                }
            }
        } catch (Exception e) {
            pref = false;
        } finally {
            JapeSession.close(hnd);
        }

        return pref;
    }

    public String parserCNPJByChave(final String chaveAcesso) {
        return chaveAcesso.substring(6, 20);
    }

    public Empresa buildEmpresaByChaveAcesso(final String chaveAcesso) throws Exception {

        JapeSession.SessionHandle hnd = null;

        try {
            hnd = JapeSession.open();
            final String cnpj = chaveAcesso.substring(6, 20);
            final Collection<DynamicVO> empresas = (Collection<DynamicVO>) this.dwfEntityFacade
                    .findByDynamicFinderAsVO(new FinderWrapper("Empresa", "this.CGC = ?", new Object[] { cnpj }));
            if (empresas == null || empresas.size() == 0) {
                throw new Exception(String.format("Nenhuma Empresa encontrada para o CNPJ %s", cnpj));
            }
            final DynamicVO empresaVO = empresas.iterator().next();
            return this.empresa = new Empresa(empresaVO);

        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }

    }

    public Empresa buildEmpresaByCodEmp(final String codEmp) throws Exception {

        JapeSession.SessionHandle hnd = null;

        try {
            hnd = JapeSession.open();
            final DynamicVO empresaVO = (DynamicVO) this.dwfEntityFacade.findEntityByPrimaryKeyAsVO("Empresa",
                    new Object[] { BigDecimalUtil.valueOf(codEmp) });
            this.empresa = new Empresa(empresaVO);
            this.preparaDadosParam();
            return this.empresa;

        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }
    }

    private void preparaDadosParam() {
        this.param = this.buildParamsDFeCTe(this.empresa);
    }

    protected Map<String, String> buildParamsDFeCTe(final Empresa empresa) {
        JapeSession.SessionHandle hnd = null;
        final Map<String, String> params = new HashMap<String, String>();
        params.put("xmlAssinado", "true");
        params.put("uf", empresa.uf);
        params.put("cnpj", empresa.cgc);
        params.put("tipoAmbiente", empresa.ambienteNFe);
        params.put("opcaoEnvio", "1");
        params.put("versao", "2.00");
        try {
            hnd = JapeSession.open();
            params.put("debug.xml.log",
                    String.valueOf(MGECoreParameter.getParameterAsBoolean("com.imprimir.xml.sannfe.log")));
        } catch (Exception ex) {
        } finally {
            JapeSession.close(hnd);
        }
        return params;
    }

    public Empresa getEmpresa() {
        return this.empresa;
    }

    public Element buildEntityMsgDownload(final String chaveAcesso, final String codEmp, final String nameElement,
            final String msg) {
        final Element msgDown = new Element(nameElement);
        msgDown.addContent((Content) new Element("CHAVEACESSO").setText(chaveAcesso));
        msgDown.addContent((Content) new Element("CODEMP").setText(codEmp));
        msgDown.addContent((Content) new Element("MSG").setText(msg));
        msgDown.addContent((Content) new Element("RETORNOSEFAZ").setText("N\u00e3o"));
        msgDown.addContent((Content) new Element("ACAO").setText("DOWNLOAD"));
        return msgDown;
    }

    public BigDecimal getValueOrZero(final String value) {
        BigDecimal result = BigDecimal.ZERO;
        try {
            result = new BigDecimal(value);
        } catch (Exception ex) {
        }
        return result;
    }

    public String getDescriptionFieldOpc(final String table, final String field, final String valor) throws Exception {
        final FieldOption fo = DataDictionaryUtils.getFieldOptionPorValor(table, field, valor);
        return fo.getDescription();
    }

    public void downloadXMLCTeDFe(final String chaveAcesso) throws Exception {
        this.chaveAcesso = chaveAcesso;
        this.envioServiceDFeEReturnSefaz();
    }

    private Element envioServiceDFeEReturnSefaz() throws Exception {

        JapeSession.SessionHandle hnd = null;

        try {

            hnd = JapeSession.open();

            final Element cabServicoEl = new Element("consSitCTe", this.getNamespace());
            XMLUtils.setAttibuteValue(cabServicoEl, "versao", (Object) "2.00");
            XMLUtils.addContentElement(cabServicoEl, "tpAmb", (Object) "1");
            XMLUtils.addContentElement(cabServicoEl, "xServ", (Object) "CONSULTAR");
            XMLUtils.addContentElement(cabServicoEl, "chCTe", (Object) this.chaveAcesso);
            XMLUtils.setNamespaceRecursively(cabServicoEl, this.getNamespace());
            final Map<String, String> params = this.buildParamsDFeCTe(this.empresa);
            final NFeServiceReturn serviceReturn = SanNFe.getInstance().cteConsultaCT(new Document(cabServicoEl),
                    (Map) params);
            final Element xmlRetorno = serviceReturn.getElement();
            XMLUtils.setNamespaceRecursively(xmlRetorno, (Namespace) null);
            final BigDecimal codStatusResposta = XMLUtils.getContentChildAsBigDecimal(xmlRetorno, "cStat");
            final String motivoResp = "Motivo: " + XMLUtils.getContentChildAsString(xmlRetorno, "xMotivo");
            switch (codStatusResposta.intValue()) {
                case 138: {
                    throw new Exception("Documento localizado Chave: " + this.chaveAcesso);
                }
                case 137: {
                    throw new Exception("Nenhum documento localizado Chave: " + this.chaveAcesso);
                }
                case 653: {
                    throw new Exception(String.format("Status %s\nChave %s\n%s", codStatusResposta.toString(),
                            this.chaveAcesso, motivoResp));
                }
                case 654: {
                    throw new Exception(String.format("Status %s\nChave %s\n%s", codStatusResposta.toString(),
                            this.chaveAcesso, motivoResp));
                }
                default: {
                    throw new Exception(String.format("Status %s\nChave %s\n%s", codStatusResposta.toString(),
                            this.chaveAcesso, motivoResp));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }
    }

    private Document getDocumentToService() throws Exception {
        final Element distDFeIntEl = new Element("distDFeInt");
        XMLUtils.setAttibuteValue(distDFeIntEl, "versao", (Object) "1.00");
        XMLUtils.addContentElement(distDFeIntEl, "tpAmb", (Object) this.empresa.ambienteNFe);
        XMLUtils.addContentElement(distDFeIntEl, "cUFAutor", (Object) Estado.getCodigoEstado(this.empresa.uf));
        if (StringUtils.getNullAsEmpty(this.empresa.cgc).length() > 11) {
            XMLUtils.addContentElement(distDFeIntEl, "CNPJ", (Object) this.empresa.cgc);
        } else {
            XMLUtils.addContentElement(distDFeIntEl, "CPF", (Object) this.empresa.cgc);
        }
        XMLUtils.setNamespaceRecursively(distDFeIntEl, Constants.NAMESPACE_CTE);
        return new Document(distDFeIntEl);
    }

    private boolean processaRetornoCTe(final Element xmlRetorno) throws Exception {
        final Element retDistDFeInt = XMLUtils.SimpleXPath.selectSingleNode(xmlRetorno, "//retDistDFeInt");
        final BigDecimal codStatusResposta = XMLUtils.getContentChildAsBigDecimal(retDistDFeInt, "cStat");
        final BigDecimal maximoNSU = BigDecimalUtil
                .getValueOrZero(XMLUtils.getContentChildAsBigDecimal(retDistDFeInt, "maxNSU"));
        final EventoDFeCTe eventoDFe = new EventoDFeCTe();
        eventoDFe.setTipoAmbiente(XMLUtils.getContentChildAsString(retDistDFeInt, "tpAmb"));
        eventoDFe.setCodEmp(this.empresa.codigo);
        switch (codStatusResposta.intValue()) {
            case 138: {
                final Element loteDistDFeIntEl = XMLUtils.SimpleXPath.selectSingleNode(retDistDFeInt,
                        "//loteDistDFeInt");
                if (loteDistDFeIntEl != null) {
                    for (final Element docZip : XMLUtils.SimpleXPath.selectNodes(loteDistDFeIntEl, "docZip")) {
                        eventoDFe.limparCamposReutilizaveis();
                        eventoDFe.setNsu(StringUtils.getEmptyAsNull(docZip.getAttributeValue("NSU")));
                        eventoDFe.setSchema(StringUtils.getEmptyAsNull(docZip.getAttributeValue("schema")));
                        final String conteudoDocZip = StringUtils.getEmptyAsNull(docZip.getText());
                        if (eventoDFe.getNsu() != null && eventoDFe.getSchema() != null && conteudoDocZip != null) {
                            final byte[] compressedData = Base64Impl.decode(conteudoDocZip);
                            final GZIPInputStream gis = new GZIPInputStream(new ByteArrayInputStream(compressedData));
                            Document doc = XMLUtils.buildDocumentFromStream(gis);
                            final Element docZipEl = doc.getRootElement();
                            XMLUtils.setNamespaceRecursively(docZipEl, (Namespace) null);
                            eventoDFe.setXmlEvento(docZipEl);
                            eventoDFe.setMaxNSUAtingido(
                                    BigDecimalUtil.valueOf(eventoDFe.getNsu()).compareTo(maximoNSU) == 0);
                            try {
                                this.tratarRetornoDFeCTe(eventoDFe);
                            } catch (Exception e) {
                                e.printStackTrace();
                                final String msgErro = (e.getMessage() != null) ? e.getMessage()
                                        : "Sem mensagem de erro retorno CTe";
                                try {
                                    if (eventoDFe.getChaveAcesso() != null && eventoDFe.getXmlEvento() != null) {
                                        System.out
                                                .println("Documento n\u00e3o processado: " + eventoDFe.getChaveAcesso()
                                                        + "  " + XMLUtils.elementToString(eventoDFe.getXmlEvento()));
                                    }
                                } catch (Exception ex) {
                                }
                                JapeSession.SessionHandle hnd = null;
                                try {
                                    hnd = JapeSession.open();
                                    hnd.execWithTX((JapeSession.TXBlock) new JapeSession.TXBlock() {
                                        public void doWithTx() throws Exception {
                                            final DynamicVO docNaoProcessadoVO = (DynamicVO) EntradasCTeHelper.this.dwfEntityFacade
                                                    .getDefaultValueObjectInstance("DocumentoNaoProcessadoMDe");
                                            docNaoProcessadoVO.setProperty("CHAVEACESSO",
                                                    (Object) eventoDFe.getChaveAcesso());
                                            docNaoProcessadoVO.setProperty("CODEMP", (Object) eventoDFe.getCodEmp());
                                            docNaoProcessadoVO.setProperty("TPDOC", (Object) BigDecimal.ONE);
                                            docNaoProcessadoVO.setProperty("XMLEVENTO", (Object) XMLUtils
                                                    .elementToString(eventoDFe.getXmlEvento()).toCharArray());
                                            docNaoProcessadoVO.setProperty("MSGERRO", (Object) msgErro);
                                            docNaoProcessadoVO.setProperty("DHALTER", (Object) TimeUtils.getNow());
                                            EntradasCTeHelper.this.dwfEntityFacade.createEntity(
                                                    "DocumentoNaoProcessadoMDe", (EntityVO) docNaoProcessadoVO);
                                        }
                                    });
                                } catch (Exception eDnp) {
                                    eDnp.printStackTrace();
                                    continue;
                                } finally {
                                    JapeSession.close(hnd);
                                }
                                JapeSession.close(hnd);
                            }
                        }
                    }
                    break;
                }
                break;
            }
        }
        return false;
    }

    private void tratarRetornoDFeCTe(final EventoDFeCTe eventoDFe) throws Exception {
        System.out.println("[DEBUG] Entrando em tratarRetornoDFeCTe com chave: " + eventoDFe.getChaveAcesso());
        eventoDFe.processaXml();
        if (eventoDFe.getSchema().contains("procCTe")) {
            if (eventoDFe.getXmlEvento() != null) {
                final String tpCte = XMLUtils
                        .getContentAsString(XMLUtils.SimpleXPath.selectSingleNode(eventoDFe.getXmlEvento(), "//tpCTe"));
                if (tpCte == null) {
                    return;
                }
                final String tpServ = XMLUtils.getContentAsString(
                        XMLUtils.SimpleXPath.selectSingleNode(eventoDFe.getXmlEvento(), "//tpServ"));
                if (tpServ == null || Integer.valueOf(tpServ) == 4) {
                    return;
                }
                final Element infCte = XMLUtils.SimpleXPath.selectSingleNode(eventoDFe.getXmlEvento(), "//infCte");
                if (infCte != null) {
                    final DadosPapelCTe dados = this.resolveDadosPapelCTe(infCte);
                    final boolean isEmpresaTomadora = CTeXMLUtils.isEmpresaTomadora(eventoDFe.getXmlEvento(),
                            this.empresa.cgc);
                    if (isEmpresaTomadora || (this.prefImpCteParaEmpNaoTomadora && !isEmpresaTomadora)) {
                        final Element infProt = XMLUtils.SimpleXPath.selectSingleNode(eventoDFe.getXmlEvento(),
                                "//protCTe//infProt");
                        eventoDFe.setChaveAcesso(XMLUtils.getContentChildAsString(infProt, "chCTe"));
                        if (StringUtils.isNotEmpty((Object) eventoDFe.getChaveAcesso())) {
                            final Collection<PersistentLocalEntity> importacoes = (Collection<PersistentLocalEntity>) this.dwfEntityFacade
                                    .findByDynamicFinder(new FinderWrapper("ImportacaoXMLNotas",
                                            "this.CHAVEACESSO = ? AND this.CODEMP = ? ",
                                            new Object[] { eventoDFe.getChaveAcesso(), this.empresa.codigo }));
                            eventoDFe.setSituacao("A");
                            if (importacoes.size() == 0) {
                                JapeSession.SessionHandle hnd = null;
                                try {
                                    hnd = JapeSession.open();
                                    hnd.execWithTX((JapeSession.TXBlock) new JapeSession.TXBlock() {
                                        public void doWithTx() throws Exception {
                                            final DynamicVO importacaoVO = (DynamicVO) EntradasCTeHelper.this.dwfEntityFacade
                                                    .getDefaultValueObjectInstance("ImportacaoXMLNotas");
                                            final BigDecimal nuNota = NativeSql.getBigDecimal("NUNOTA", "TGFCAB",
                                                    "CHAVENFE = ?", new Object[] { eventoDFe.getChaveAcesso() });
                                            if (nuNota != null) {
                                                importacaoVO.setProperty("NUNOTA", (Object) nuNota);
                                            }
                                            importacaoVO.setProperty("IMPORTADOMDE", (Object) "S");
                                            importacaoVO.setProperty("NOMEARQUIVO",
                                                    (Object) "Arquivo baixado pelo DF-e");
                                            importacaoVO.setProperty("CODEMP",
                                                    (Object) EntradasCTeHelper.this.empresa.codigo);
                                            importacaoVO.setProperty("CHAVEACESSO",
                                                    (Object) eventoDFe.getChaveAcesso());
                                            importacaoVO.setProperty("TIPO", (Object) eventoDFe.getTipoDocFiscal());
                                            importacaoVO.setProperty("CODUSUIMP", (Object) BigDecimal.ZERO);
                                            importacaoVO.setProperty("DHIMPORT", (Object) TimeUtils.getNow());
                                            importacaoVO.setProperty("TIPIMPCTE", (Object) "T");
                                            importacaoVO.setProperty("SITUACAOCTE", (Object) eventoDFe.getSituacao());
                                            importacaoVO.setProperty("PAPELCTE", (Object) dados.papel);
                                            importacaoVO.setProperty("ULTEVEDFE", (Object) eventoDFe.getDescrEvento());
                                            importacaoVO.setProperty("TIPOCTE", (Object) tpCte);
                                            importacaoVO.setProperty("DTAUTORIZACAO",
                                                    (Object) eventoDFe.getDtAutorizacao());
                                            importacaoVO.setProperty("NATUREZAOPER",
                                                    (Object) eventoDFe.getDescrNatOper());
                                            importacaoVO.setProperty("CNPJREMET",
                                                    (Object) eventoDFe.getCnpjCpfRemetente());
                                            importacaoVO.setProperty("CODPARCREMET",
                                                    (Object) eventoDFe.getCodParcRemetente());
                                            importacaoVO.setProperty("CNPJDEST",
                                                    (Object) eventoDFe.getCnpjCpfDestinatario());
                                            importacaoVO.setProperty("CODPARCDEST",
                                                    (Object) eventoDFe.getCodParcDestinatario());
                                            importacaoVO.setProperty("CNPJEXPED",
                                                    (Object) eventoDFe.getCnpjCpfExpedidor());
                                            importacaoVO.setProperty("CODPARCEXPED",
                                                    (Object) eventoDFe.getCodParcExpedidor());
                                            importacaoVO.setProperty("CNPJRECEB",
                                                    (Object) eventoDFe.getCnpjCpfRecebedor());
                                            importacaoVO.setProperty("CODPARCRECEB",
                                                    (Object) eventoDFe.getCodParcRecebedor());
                                            importacaoVO.setProperty("CFOPXML", (Object) eventoDFe.getCfops());
                                            importacaoVO.setProperty("TOMADORCTE",
                                                    (Object) (isEmpresaTomadora ? "S" : "N"));
                                            importacaoVO.setProperty("XNOMEEMIT", (Object) eventoDFe.getNomeEmitente());
                                            importacaoVO.setProperty("XNOMEDEST",
                                                    (Object) eventoDFe.getNomeDestinatario());
                                            importacaoVO.setProperty("XNOMETRANSP",
                                                    (Object) eventoDFe.getNomeTransportadora());
                                            importacaoVO.setProperty("XNOMETOMA", (Object) eventoDFe.getNomeTomador());
                                            if (EntradasCTeHelper.this.temLicencaPortalImpXml) {
                                                final BigDecimal numeroNota = BigDecimalUtil
                                                        .valueOf(eventoDFe.getChaveAcesso().substring(25, 34));
                                                importacaoVO.setProperty("NUMNOTA", (Object) numeroNota);
                                                final String dhEmissao = this.getDhEmissao(eventoDFe);
                                                if (!StringUtils.isEmpty(dhEmissao)) {
                                                    importacaoVO.setProperty("DHEMISS",
                                                            (Object) new Timestamp(MDeUtils.yyyymmddThhmmss
                                                                    .parse(dhEmissao.substring(0, 19)).getTime()));
                                                }
                                                importacaoVO.setProperty("VLRNOTA", (Object) eventoDFe.getVlrNota());
                                            }
                                            if (StringUtils.isNotEmpty((Object) eventoDFe.getCnpjCpfEmitente())) {
                                                final Collection<DynamicVO> parceiros = (Collection<DynamicVO>) ImportacaoXMLNotasUtils
                                                        .buscarParceiroFornecedor(eventoDFe.getCnpjCpfEmitente(),
                                                                EntradasCTeHelper.this.dwfEntityFacade);
                                                if (!parceiros.isEmpty()) {
                                                    final Iterator<DynamicVO> iterator = parceiros.iterator();
                                                    if (iterator.hasNext()) {
                                                        final DynamicVO parcVO = iterator.next();
                                                        final BigDecimal codParc = parcVO.asBigDecimal("CODPARC");
                                                        importacaoVO.setProperty("CODPARC", (Object) codParc);
                                                        importacaoVO.setProperty("CNPJPARC",
                                                                (Object) eventoDFe.getCnpjCpfEmitente());
                                                    }
                                                }
                                            }
                                            if (EntradasCTeHelper.this.codTipOperCTeTerceiro != null) {
                                                importacaoVO.setProperty("CODTIPOPER",
                                                        (Object) EntradasCTeHelper.this.codTipOperCTeTerceiro);
                                            }
                                            importacaoVO.setProperty("XML", (Object) XMLUtils
                                                    .elementToString(eventoDFe.getXmlEvento()).toCharArray());
                                            importacaoVO.setProperty("DTVENC", (Object) eventoDFe.getDtVencimento());
                                            importacaoVO.setProperty("SERIEDOC", (Object) eventoDFe.getSerie());
                                            EntradasCTeHelper.this.getChavesReferenciadas(importacaoVO, eventoDFe);
                                            EntradasCTeHelper.this.dwfEntityFacade.createEntity("ImportacaoXMLNotas",
                                                    (EntityVO) importacaoVO);
                                            MDeUtils.inserirDocsReferenciados(EntradasCTeHelper.this.dwfEntityFacade,
                                                    importacaoVO.asBigDecimal("NUARQUIVO"), eventoDFe.getChavesRef());
                                            eventoDFe.setStatus("C");
                                            System.out.println("[DEBUG] Gravando evento MDe - tentativa de cast");
                                            MDeUtils.gravarEvento(EntradasCTeHelper.this.dwfEntityFacade,
                                                    (EventoDFe) ((Object) eventoDFe));
                                        }

                                        private String getDhEmissao(final EventoDFeCTe eventoDFe) {
                                            String dhEmissao = XMLUtils
                                                    .getContentChildAsString(eventoDFe.getXmlEvento(), "dhEmi");
                                            if (dhEmissao == null) {
                                                dhEmissao = XMLUtils.SimpleXPath.getNodeText(eventoDFe.getXmlEvento(),
                                                        ".//dhEmi");
                                            }
                                            return dhEmissao;
                                        }
                                    });
                                } finally {
                                    JapeSession.close(hnd);
                                }
                                JapeSession.close(hnd);
                            } else {
                                final PersistentLocalEntity importacao = importacoes.iterator().next();
                                final DynamicVO importacaoVO = (DynamicVO) importacao.getValueObject();
                                if (!"A".equals(importacaoVO.asString("SITUACAOCTE"))) {
                                    importacaoVO.setProperty("SITUACAOCTE", (Object) eventoDFe.getSituacao());
                                    this.alterarDadosImportacao(importacao, importacaoVO, eventoDFe);
                                }
                            }
                        }
                    }
                }
            }
        } else if (eventoDFe.getSchema().contains("procEventoCTe")) {
            final Element infEvento = XMLUtils.SimpleXPath.selectSingleNode(eventoDFe.getXmlEvento(),
                    "//eventoCTe//infEvento");
            if (infEvento != null) {
                eventoDFe.setChaveAcesso(XMLUtils.getContentChildAsString(infEvento, "chCTe"));
                eventoDFe.setTipoEvento(XMLUtils.getContentChildAsString(infEvento, "tpEvento"));
                this.atualizarSituacaoCTe(eventoDFe);
            }
        }
    }

    private void getChavesReferenciadas(final DynamicVO importacaoVO, final EventoDFeCTe eventoDFe) throws Exception {
        final Element chaves = eventoDFe.getChavesRef();
        if (!StringUtils.isEmpty((Object) chaves)) {
            final String docs = XMLUtils.elementToString(chaves);
            importacaoVO.setProperty("DOCSREF", (Object) docs.toCharArray());
        }
    }

    private void atualizarSituacaoCTe(final EventoDFeCTe eventoDFe) throws Exception {
        final Collection<PersistentLocalEntity> importacoes = (Collection<PersistentLocalEntity>) this.dwfEntityFacade
                .findByDynamicFinder(
                        new FinderWrapper("ImportacaoXMLNotas", "this.CHAVEACESSO = ? AND this.CODEMP = ? ",
                                new Object[] { eventoDFe.getChaveAcesso(), this.empresa.codigo }));
        if (!importacoes.isEmpty()) {
            final PersistentLocalEntity importacao = importacoes.iterator().next();
            final DynamicVO importacaoVO = (DynamicVO) importacao.getValueObject();
            final String ultSituacaoCte = importacaoVO.asString("SITUACAOCTE");
            final boolean atualizarSituacao = !StringUtils.isEmpty(ultSituacaoCte)
                    && !ultSituacaoCte.equals(eventoDFe.getSituacao());
            final boolean atualizarUltEvento = !StringUtils.isEmpty(eventoDFe.getDescrEvento()) && !StringUtils
                    .getNullAsEmpty(importacaoVO.asString("ULTEVEDFE")).equals(eventoDFe.getDescrEvento());
            if (atualizarSituacao || atualizarUltEvento) {
                if (atualizarSituacao) {
                    importacaoVO.setProperty("SITUACAOCTE", (Object) eventoDFe.getSituacao());
                }
                this.alterarDadosImportacao(importacao, importacaoVO, eventoDFe);
            }
        }
    }

    public void alterarDadosImportacao(final PersistentLocalEntity importacao, final DynamicVO importacaoVO,
            final EventoDFeCTe eventoDFe) throws Exception {
        System.out.println("[DEBUG] Iniciando alterarDadosImportacao para chave: " + eventoDFe.getChaveAcesso());
        JapeSession.SessionHandle hnd = null;
        try {
            hnd = JapeSession.open();
            hnd.execWithTX((JapeSession.TXBlock) new JapeSession.TXBlock() {
                public void doWithTx() throws Exception {
                    importacaoVO.setProperty("CODEMP", (Object) EntradasCTeHelper.this.empresa.codigo);
                    final boolean atualizarUltEvento = !StringUtils.isEmpty(eventoDFe.getDescrEvento()) && !StringUtils
                            .getNullAsEmpty(importacaoVO.asString("ULTEVEDFE")).equals(eventoDFe.getDescrEvento());
                    if (atualizarUltEvento) {
                        importacaoVO.setProperty("ULTEVEDFE", (Object) eventoDFe.getDescrEvento());
                    }
                    importacao.setValueObject((EntityVO) importacaoVO);
                    MDeUtils.gravarEvento(EntradasCTeHelper.this.dwfEntityFacade, (EventoDFe) ((Object) eventoDFe));
                }
            });
        } finally {
            JapeSession.close(hnd);
        }
        JapeSession.close(hnd);
    }

    private DadosPapelCTe resolveDadosPapelCTe(final Element infCte) throws Exception {
        final DadosPapelCTe dados = new DadosPapelCTe();
        int qtdPapeis = 0;
        final String cnpjTomador = this.getCNPJFromSource(infCte, "//ide//toma4");
        final String cnpjRemetente = this.getCNPJFromSource(infCte, "//rem");
        final String cnpjExpedidor = this.getCNPJFromSource(infCte, "//exped");
        final String cnpjRecebedor = this.getCNPJFromSource(infCte, "//receb");
        final String cnpjDestinatario = this.getCNPJFromSource(infCte, "//dest");
        dados.cnpj = this.empresa.cgc;
        if (dados.cnpj.equals(cnpjTomador)) {
            dados.papel = "T";
            ++qtdPapeis;
        }
        if (dados.cnpj.equals(cnpjRemetente)) {
            dados.papel = "R";
            ++qtdPapeis;
        }
        if (dados.cnpj.equals(cnpjExpedidor)) {
            dados.papel = "E";
            ++qtdPapeis;
        }
        if (dados.cnpj.equals(cnpjRecebedor)) {
            dados.papel = "C";
            ++qtdPapeis;
        }
        if (dados.cnpj.equals(cnpjDestinatario)) {
            dados.papel = "D";
            ++qtdPapeis;
        }
        if (qtdPapeis > 1) {
            dados.papel = null;
        }
        return dados;
    }

    public void processarCTes(final ServiceContext ctx) throws Exception {

        JapeSessionContext.putProperty("br.com.sankhya.com.CentralCompraVenda", Boolean.TRUE);

        Element params = XMLUtils.getRequiredChild(ctx.getRequestBody(), "params");

        String nuArquivos = XMLUtils.getRequiredAttributeAsString(params, "nuArquivos");

        final BigDecimal codUsuLogado = AuthenticationInfo.getCurrent().getUserID();
        final String nomUsuLogado = AuthenticationInfo.getCurrent().getName();

        ImportacaoXMLNotasSPBean importacaoSpBean = new ImportacaoXMLNotasSPBean();

        PreferenciasImportacaoBean preferenciasBean = new PreferenciasImportacaoBean();

        Element requesBody = new Element("requestBody");

        preferenciasBean.params.removeChild("paramsCte");

        Element preferenciasCTeElem = buildPreferenciaCTe(BigDecimal.ZERO);
        preferenciasBean.params.addContent((Content) preferenciasCTeElem);

        requesBody.addContent((Content) preferenciasBean.params);

        ServiceContext fakeCtx = new ServiceContext(null);
        fakeCtx.setRequestBody(requesBody);
        fakeCtx.makeCurrent();

        String[] arquivos = nuArquivos.trim().replaceAll("\\s+", "").split(",");
        String IDProcesso = UIDGenerator.getNextID().toUpperCase();

        StringBuffer queUpdIdProcesso = new StringBuffer();
        queUpdIdProcesso.append(
                "UPDATE TGFIXN SET AD_IDENTIFICADOR='br.com.sankhya.handz.entrada.de.cte.social', IDPROCESSO = '")
                .append(IDProcesso).append("' ");
        queUpdIdProcesso.append(" WHERE NUARQUIVO IN(");

        int countArq = 0;

        Collection<BigDecimal> nuArquivosList = new ArrayList<BigDecimal>();
        byte b;
        int i;
        String[] arrayOfString1;
        for (i = (arrayOfString1 = arquivos).length, b = 0; b < i;) {
            String arquivo = arrayOfString1[b];
            BigDecimal nuArquivo = BigDecimalUtil.valueOf(arquivo);

            if (countArq > 0) {
                queUpdIdProcesso.append(", ");
            }

            queUpdIdProcesso.append(nuArquivo);

            countArq++;

            nuArquivosList.add(nuArquivo);
            b++;
        }

        final Collection<BigDecimal> nuArquivosOriginalList = nuArquivosList;

        queUpdIdProcesso.append(")");

        executarUpdateQuery(queUpdIdProcesso.toString());

        final StringBuffer sbResponse = new StringBuffer();
        final StringBuffer sbError = new StringBuffer();
        final StringBuffer sbConfirmados = new StringBuffer();

        int qtdProcessados = 0;

        Collection<BigDecimal> nuArquivosNaoProcessados = new ArrayList<BigDecimal>();

        for (BigDecimal nuArquivo : nuArquivosList) {

            try {

                preferenciasBean.setNuarquivo(nuArquivo);

                Collection<DynamicVO> usuarioImportacaoXML = this.dwfEntityFacade
                        .findByDynamicFinderAsVO(new FinderWrapper("Usuario",
                                "this.NOMEUSU = 'XML' AND (this.DTLIMACESSO IS NULL OR this.DTLIMACESSO >= TRUNC(SYSDATE))"));

                if (usuarioImportacaoXML == null || usuarioImportacaoXML.size() == 0) {
                    throw new Exception("Usu\u00E1rio XML n\u00E3o encontrado ou limite de acesso expirou!");
                }

                DynamicVO usuarioVO = usuarioImportacaoXML.iterator().next();

                StringBuffer authID = new StringBuffer();
                authID.append(System.currentTimeMillis()).append(':').append(usuarioVO.asBigDecimal("CODUSU"))
                        .append(':')
                        .append(hashCode());

                AuthenticationInfo auth = new AuthenticationInfo(usuarioVO.asString("NOMEUSU"),
                        usuarioVO.asBigDecimalOrZero("CODUSU"),
                        usuarioVO.asBigDecimalOrZero("CODGRUPO"), new Integer(authID.toString().hashCode()));
                auth.makeCurrent();
                fakeCtx.setAutentication(auth);

                importacaoSpBean.processarArquivo(fakeCtx);

                Element avisos = fakeCtx.getBodyElement().getChild("avisos");

                StringBuffer query = new StringBuffer("UPDATE TGFIXN SET AD_IDENTIFICADOR = NULL, IDPROCESSO = NULL");
                query.append(" WHERE NUARQUIVO = " + nuArquivo);
                executarUpdateQuery(query.toString());

                if (avisos != null) {
                    nuArquivosNaoProcessados.add(nuArquivo);
                    continue;
                }
                qtdProcessados++;

            } catch (Exception eDnp) {
                RegistrarLog.gravar_erro(eDnp);
                throw new Exception("#ProcessamentoXMLCTe Erro Arquivo " + BigDecimalUtil.getValueOrZero(nuArquivo)
                        + "\n" + eDnp.getMessage());
            }
        }

        if (nuArquivosNaoProcessados.size() > 0) {
            nuArquivosList = executeProssRollback(nuArquivosList, nuArquivosNaoProcessados, true);
        }

        if (nuArquivosList.size() == 0) {
            sbResponse.append("Nenhum arquivo foi processado no Portal de importa\u00E7\u00E3o XML");

            Element entity = new Element("retorno");
            XMLUtils.addContentElement(entity, "RESPONSE", sbResponse.toString());

            ctx.getBodyElement().addContent((Content) entity);

            return;
        }
        final BigDecimal codTipOperCabCTeEst = BigDecimalUtil
                .getValueOrZero(XMLUtils.getContentChildAsBigDecimal(preferenciasCTeElem, "codTipOperCabCTe"));
        final BigDecimal codTipOperCabCTeInter = BigDecimalUtil
                .getValueOrZero(XMLUtils.getContentChildAsBigDecimal(preferenciasCTeElem, "codTipOperCabCTeInter"));

        final int qtdProcessadosFinal = qtdProcessados;

        JapeSession.SessionHandle hnd = null;
        final Collection<BigDecimal> nuArquivosListFinal = nuArquivosList;

        try {
            hnd = JapeSession.open();

            hnd.execWithTX(new JapeSession.TXBlock() {
                public void doWithTx() throws Exception {
                    JdbcWrapper jdbc = null;
                    try {
                        jdbc = EntradasCTeHelper.this.dwfEntityFacade.getJdbcWrapper();
                        jdbc.openSession();

                        NativeSql queryNotasVinculadas = EntradasCTeHelper.this.buildNotasVinculadasAoCTe(jdbc);

                        for (BigDecimal nuArquivo : nuArquivosListFinal) {

                            Collection<PersistentLocalEntity> importacaoXml = EntradasCTeHelper.this.dwfEntityFacade
                                    .findByDynamicFinder(new FinderWrapper("ImportacaoXMLNotas", "this.NUARQUIVO = ? ",
                                            new Object[] { nuArquivo }));

                            if (importacaoXml != null && importacaoXml.size() > 0) {
                                PersistentLocalEntity persistenteImp = importacaoXml.iterator().next();
                                DynamicVO importacaoXMLVO = (DynamicVO) persistenteImp.getValueObject();

                                importacaoXMLVO.setProperty("AD_CODUSURECEB", codUsuLogado);
                                importacaoXMLVO.setProperty("AD_DHUSURECEB", TimeUtils.getNow());

                                if (importacaoXMLVO.asInt("STATUS") == 2) {

                                    BigDecimal nuNota = importacaoXMLVO.asBigDecimalOrZero("NUNOTA");

                                    if (nuNota.intValue() > 0) {

                                        PersistentLocalEntity cte = EntradasCTeHelper.this.dwfEntityFacade
                                                .findEntityByPrimaryKey("CabecalhoNota", new Object[] { nuNota });
                                        DynamicVO cteVO = (DynamicVO) cte.getValueObject();

                                        EntradasCTeHelper.this.dwfEntityFacade
                                                .removeByCriteria(new FinderWrapper("NotaConhecimentoTransporte",
                                                        "this.NUNOTA = ?", new Object[] { nuNota }));

                                        String chaveCTe = importacaoXMLVO.asString("CHAVEACESSO");

                                        queryNotasVinculadas.setNamedParameter("CHAVECTE", chaveCTe);

                                        ResultSet rs = queryNotasVinculadas.executeQuery();

                                        boolean existsInterEstadual = false;

                                        while (rs.next()) {

                                            if (rs.getBigDecimal("NROUNICO") == null) {
                                                continue;
                                            }

                                            DynamicVO notasConhecimentoVO = (DynamicVO) EntradasCTeHelper.this.dwfEntityFacade
                                                    .getDefaultValueObjectInstance("NotaConhecimentoTransporte");
                                            notasConhecimentoVO.setPrimaryKey(null);
                                            notasConhecimentoVO.setProperty("SEQUENCIA", null);

                                            notasConhecimentoVO.setProperty("NUNOTA", nuNota);
                                            notasConhecimentoVO.setProperty("AD_NUNOTA", rs.getBigDecimal("NROUNICO"));

                                            if (rs.getTimestamp("DTFATUR") != null) {
                                                notasConhecimentoVO.setProperty("DTEMISSAO",
                                                        rs.getTimestamp("DTFATUR"));
                                            }

                                            if (rs.getString("SERIE_NOTA") != null) {
                                                notasConhecimentoVO.setProperty("SERIE", rs.getString("SERIE_NOTA"));
                                            }

                                            if (rs.getBigDecimal("NRO_NOTA") != null) {
                                                notasConhecimentoVO.setProperty("NUMERO",
                                                        rs.getBigDecimal("NRO_NOTA").toString());
                                            }

                                            notasConhecimentoVO.setProperty("CHAVENFE", rs.getString("CHAVENFE"));
                                            notasConhecimentoVO.setProperty("VLRNOTA", rs.getBigDecimal("VALORNOTA"));
                                            notasConhecimentoVO.setProperty("CODMODDOC", BigDecimalUtil.valueOf(55L));

                                            EntradasCTeHelper.this.dwfEntityFacade.createEntity(
                                                    "NotaConhecimentoTransporte", (EntityVO) notasConhecimentoVO);

                                            BigDecimal countaInterstadual = NativeSql.getBigDecimal("COUNT(1)",
                                                    "TGFITE I", "I.NUNOTA = ? AND I.CODCFO > 6000",
                                                    new Object[] { rs.getBigDecimal("NROUNICO") });

                                            if (!existsInterEstadual && countaInterstadual.intValue() > 0) {
                                                existsInterEstadual = true;
                                            }
                                        }

                                        boolean updateCTe = false;

                                        if (existsInterEstadual && codTipOperCabCTeInter.intValue() > 0
                                                && cteVO.asInt("CODTIPOPER") != codTipOperCabCTeInter.intValue()) {
                                            cteVO.setProperty("CODTIPOPER", codTipOperCabCTeInter);
                                            cteVO.setProperty("DHTIPOPER", ComercialUtils
                                                    .getTipoOperacao(codTipOperCabCTeInter).asTimestamp("DHALTER"));

                                            updateCTe = true;
                                        } else if (!existsInterEstadual
                                                && cteVO.asInt("CODTIPOPER") != codTipOperCabCTeEst.intValue()) {
                                            cteVO.setProperty("CODTIPOPER", codTipOperCabCTeEst);
                                            cteVO.setProperty("DHTIPOPER", ComercialUtils
                                                    .getTipoOperacao(codTipOperCabCTeEst).asTimestamp("DHALTER"));

                                            updateCTe = true;
                                        }

                                        if (importacaoXMLVO.asInt("CODTIPVENDA") > 0) {

                                            DynamicVO codTipVendaVO = ComercialUtils
                                                    .getTipoNegociacao(importacaoXMLVO.asBigDecimal("CODTIPVENDA"));

                                            if (codTipVendaVO != null) {
                                                cteVO.setProperty("CODTIPVENDA",
                                                        codTipVendaVO.asBigDecimal("CODTIPVENDA"));
                                                cteVO.setProperty("DHTIPVENDA", codTipVendaVO.asTimestamp("DHALTER"));

                                                updateCTe = true;
                                            }
                                        }

                                        if (updateCTe) {
                                            cte.setValueObject((EntityVO) cteVO);
                                        }
                                    } else {
                                        sbError.append("</br>#O CTe: " + importacaoXMLVO.asString("CHAVEACESSO")
                                                + " depois de processado, n\u00E3o gerou NUNOTA.");
                                    }
                                } else {
                                    sbError.append("</br>#Status do CTe: " + importacaoXMLVO.asString("CHAVEACESSO")
                                            + ", depois de processado.\n" + importacaoXMLVO.asInt("STATUS") + "-"
                                            + DataDictionaryUtils
                                                    .getFieldOptionPorValor("TGFIXN", "STATUS",
                                                            importacaoXMLVO.asBigDecimal("STATUS").toString())
                                                    .getDescription());
                                }

                                persistenteImp.setValueObject((EntityVO) importacaoXMLVO);
                            }
                        }

                        int qtdConfirmados = 0;
                        int qtdNaoConfirmados = 0;

                        Collection<BigDecimal> nuNotaCTeConfirmados = new ArrayList<BigDecimal>();

                        NativeSql sqlDeleteNFTemp = new NativeSql(jdbc);
                        sqlDeleteNFTemp.appendSql("DELETE FROM LGNFENENCCTE_TEMP WHERE CHAVECTE = :CHAVECTE");
                        sqlDeleteNFTemp.setReuseStatements(true);

                        Timestamp dhInc = TimeUtils.getNow();

                        NativeSql sqlInsertNFTemp = new NativeSql(jdbc);
                        sqlInsertNFTemp.appendSql(
                                "INSERT INTO AD_LGNFENENCCTE(CHAVENFE, NUNOTA, NRONOTA, STATUSNOTA, CHAVECTE, NROCTE, CNPJEMISSOR, CNPJDEST, CODUSU, DHINC) ");
                        sqlInsertNFTemp.appendSql(
                                " SELECT L.CHAVENFE, L.NUNOTA, L.NRONOTA, L.STATUSNOTA, L.CHAVECTE, L.NROCTE, L.CNPJEMISSOR, L.CNPJDEST, :CODUSU, :DHINC ");
                        sqlInsertNFTemp.appendSql(" FROM LGNFENENCCTE_TEMP L WHERE L.CHAVECTE = :CHAVECTE");
                        sqlInsertNFTemp.setNamedParameter("CODUSU", codUsuLogado);
                        sqlInsertNFTemp.setNamedParameter("DHINC", dhInc);
                        sqlInsertNFTemp.setReuseStatements(true);

                        Collection<BigDecimal> nuArquivosNaoConfirmado = new ArrayList<BigDecimal>();

                        for (BigDecimal nuArquivo : nuArquivosListFinal) {

                            DynamicVO importacaoXMLVO = (DynamicVO) EntradasCTeHelper.this.dwfEntityFacade
                                    .findEntityByPrimaryKeyAsVO("ImportacaoXMLNotas", new Object[] { nuArquivo });
                            String chaveCTe = importacaoXMLVO.asString("CHAVEACESSO");

                            if (importacaoXMLVO.asInt("STATUS") == 2) {

                                BigDecimal nuNota = importacaoXMLVO.asBigDecimalOrZero("NUNOTA");

                                if (nuNota.intValue() > 0) {

                                    Collection<PersistentLocalEntity> faturasLanc = EntradasCTeHelper.this.dwfEntityFacade
                                            .findByDynamicFinder(new FinderWrapper("AD_FATFRETELANC",
                                                    "this.NUARQUIVO = ?", new Object[] { nuArquivo }));

                                    if (faturasLanc != null && faturasLanc.size() > 0) {
                                        PersistentLocalEntity persistentFat = faturasLanc.iterator().next();

                                        DynamicVO faturaVO = (DynamicVO) persistentFat.getValueObject();
                                        String nroFatura = faturaVO.asString("NROFAT");
                                        BigDecimal vlrFatura = faturaVO.asBigDecimal("VLRFAT");
                                        Timestamp dtVencFatura = faturaVO.asTimestamp("DTVENC");

                                        FinderWrapper finderFin = new FinderWrapper("Financeiro",
                                                "this.NUNOTA = ? AND this.CHAVECTE = ?",
                                                new Object[] { nuNota, chaveCTe });
                                        finderFin.setOrderBy("this.NUFIN");
                                        Collection<PersistentLocalEntity> financeirosCte = EntradasCTeHelper.this.dwfEntityFacade
                                                .findByDynamicFinder(finderFin);

                                        if (financeirosCte != null && financeirosCte.size() > 0) {
                                            for (PersistentLocalEntity financeiroCte : financeirosCte) {
                                                DynamicVO finVO = (DynamicVO) financeiroCte.getValueObject();

                                                finVO.setProperty("HISTORICO",
                                                        String.format("Fatura Nro %s no valor total de R$ %s",
                                                                new Object[] { nroFatura,
                                                                        BigDecimalUtil.formatCurrency(vlrFatura, 2) }));
                                                finVO.setProperty("DTVENC", dtVencFatura);

                                                finVO.setProperty("AD_NROFATURACTE", nroFatura);
                                                finVO.setProperty("AD_VLRFATURACTE", vlrFatura);

                                                financeiroCte.setValueObject((EntityVO) finVO);
                                            }
                                        }
                                    }

                                    DynamicVO notaVO = null;

                                    try {
                                        BarramentoRegra barramento = BarramentoRegra.build(CACHelper.class,
                                                "regrasCAC.xml", AuthenticationInfo.getCurrent());

                                        PrePersistEntityState persistentConf = ConfirmacaoNotaHelper
                                                .confirmarNota(nuNota, barramento, false);
                                        notaVO = persistentConf.getNewVO();

                                        if (!"L".equals(notaVO.asString("STATUSNOTA"))) {
                                            StringBuffer erros = new StringBuffer();

                                            if (!barramento.getErros().isEmpty()) {
                                                for (Exception e : barramento.getErros()) {
                                                    if (erros.toString().length() > 0) {
                                                        erros.append("\n");
                                                    }
                                                    erros.append(e.getMessage());
                                                }
                                            }

                                            if (barramento.getMensagens() != null
                                                    && !barramento.getMensagens().isEmpty()) {
                                                erros.append("\nMotivo: ")
                                                        .append(((String) barramento.getMensagens().iterator().next())
                                                                .toString());
                                            }

                                            if (erros.length() > 0) {
                                                sbError.append("</br>#Mensagem ao confirmar o CTe: "
                                                        + notaVO.asString("CHAVECTE") + "\n" + erros.toString());
                                                qtdNaoConfirmados++;

                                                nuArquivosNaoConfirmado.add(nuArquivo);
                                            } else {
                                                sbError.append("</br>#CTe: " + notaVO.asString("CHAVECTE") + "\n"
                                                        + "N\u00E3o foi confirmado, mas n\u00E3o identificamos a causa da n\u00E3o confirma\u00E7\u00E3o!");
                                                qtdNaoConfirmados++;

                                                nuArquivosNaoConfirmado.add(nuArquivo);
                                            }
                                        } else {
                                            faturasLanc = EntradasCTeHelper.this.dwfEntityFacade
                                                    .findByDynamicFinder(new FinderWrapper("AD_FATFRETELANC",
                                                            "this.NUARQUIVO = ?", new Object[] { nuArquivo }));

                                            if (faturasLanc != null && faturasLanc.size() > 0) {
                                                PersistentLocalEntity persistentFat = faturasLanc.iterator().next();

                                                DynamicVO faturaVO = (DynamicVO) persistentFat.getValueObject();
                                                faturaVO.setProperty("NROUNICOCTE", nuNota);
                                                faturaVO.setProperty("VLRCTE", notaVO.asBigDecimal("VLRNOTA"));

                                                persistentFat.setValueObject((EntityVO) faturaVO);
                                            }

                                            nuNotaCTeConfirmados.add(nuNota);

                                            String pk = "{\"NUNOTA\":\"{0}\"}".replace("{0}", nuNota.toString());

                                            String appLink = "</br><a title=\"Abrir CTe\" href=\"/mge/system.jsp#app/{1}/{2}/\" target=\"_top\"><u><b>Nro.\u00DAnico: {0} - Abrir na Central</b></u></a>"
                                                    .replace("{0}", nuNota.toString());
                                            String url = appLink.replace("{1}", Base64Impl
                                                    .encode("br.com.sankhya.com.mov.CentralNotas".getBytes()).trim());
                                            url = url.replace("{2}", Base64Impl.encode(pk.getBytes()).trim());

                                            sbConfirmados.append(url);
                                        }

                                        qtdConfirmados++;

                                    } catch (Exception ignored) {

                                        if (notaVO != null) {
                                            sbError.append("</br>#Mensagem ao confirmar o CTe: "
                                                    + notaVO.asString("CHAVECTE") + "\n" + ignored.getMessage());
                                        } else {
                                            sbError.append("</br>#Mensagem ao confirmar o CTe: " + chaveCTe + "\n"
                                                    + ignored.getMessage());
                                        }

                                        qtdNaoConfirmados++;

                                        nuArquivosNaoConfirmado.add(nuArquivo);

                                        RegistrarLog.gravar_erro(ignored);
                                    }
                                } else {
                                    sbError.append("</br>#O CTe: " + importacaoXMLVO.asString("CHAVEACESSO")
                                            + " n\u00E3o gerou NUNOTA.");
                                }
                            } else if (importacaoXMLVO.asInt("STATUS") == 3 || importacaoXMLVO.asInt("STATUS") == 4) {
                                sbError.append("</br>#Status do CTe: " + importacaoXMLVO.asString("CHAVEACESSO") + "\n"
                                        + importacaoXMLVO.asInt("STATUS") + "-"
                                        + DataDictionaryUtils
                                                .getFieldOptionPorValor("TGFIXN", "STATUS",
                                                        importacaoXMLVO.asBigDecimal("STATUS").toString())
                                                .getDescription());
                            }

                            sqlDeleteNFTemp.setNamedParameter("CHAVECTE", chaveCTe);
                            sqlDeleteNFTemp.executeUpdate();

                            sqlInsertNFTemp.setNamedParameter("CHAVECTE", chaveCTe);
                            sqlInsertNFTemp.executeUpdate();
                        }

                        int qtdRollBacks = 0;

                        if (qtdConfirmados <= 0 || qtdNaoConfirmados > 0) {
                            EntradasCTeHelper.this.executeProssRollback(nuArquivosOriginalList, nuArquivosOriginalList,
                                    false);

                            qtdRollBacks = nuArquivosOriginalList.size();
                        } else if (nuArquivosListFinal.size() > 0 && nuArquivosNaoConfirmado.size() > 0) {
                            EntradasCTeHelper.this.executeProssRollback(nuArquivosListFinal, nuArquivosNaoConfirmado,
                                    false);

                            qtdRollBacks = nuArquivosOriginalList.size();
                        }

                        sbResponse.append("Qtde. Processados: ").append(qtdProcessadosFinal);
                        sbResponse.append("</br>Qtde. Confirmados: ").append(qtdConfirmados);
                        sbResponse.append("</br>Qtde. N\u00E3o Confirmados: ").append(qtdNaoConfirmados);
                        sbResponse.append("</br>Qtde. Rollback: ").append(qtdRollBacks);

                        if (sbError.toString().length() > 0) {
                            sbError.append(
                                    "</br></br>Realizar o processamento ou confirma\u00E7\u00E3o dele(s) manualmente, pelo Portal de Importa\u00E7\u00E3o XML.");
                            sbResponse.append(sbError.toString());
                        } else if (qtdRollBacks == 0 && qtdConfirmados > 0 && sbConfirmados.toString().length() > 0) {
                            sbResponse.append("</br></br>CTe(s) Confirmado(s)");
                            sbResponse.append(sbConfirmados.toString());

                            if (nuNotaCTeConfirmados.size() > 0) {
                                DynamicVO faturaVO = null;

                                String nroFatura = null;
                                BigDecimal vlrFatura = null;
                                BigDecimal codParc = null;

                                StringBuffer sbNuNotaCte = new StringBuffer();

                                for (BigDecimal nuNotaCTe : nuNotaCTeConfirmados) {

                                    if (sbNuNotaCte.toString().length() > 0) {
                                        sbNuNotaCte.append(",");
                                    }

                                    sbNuNotaCte.append(nuNotaCTe.toString());

                                    if (codParc == null) {
                                        DynamicVO cteVO = (DynamicVO) EntradasCTeHelper.this.dwfEntityFacade
                                                .findEntityByPrimaryKeyAsVO("CabecalhoNota",
                                                        new Object[] { nuNotaCTe });
                                        codParc = cteVO.asBigDecimal("CODPARC");
                                    }

                                    if (faturaVO == null) {
                                        Collection<DynamicVO> faturasLanc = EntradasCTeHelper.this.dwfEntityFacade
                                                .findByDynamicFinderAsVO(new FinderWrapper("AD_FATFRETELANC",
                                                        "this.NROUNICOCTE = ?", new Object[] { nuNotaCTe }));

                                        if (faturasLanc != null && faturasLanc.size() > 0) {
                                            faturaVO = faturasLanc.iterator().next();
                                        }
                                    }
                                }

                                if (faturaVO != null) {

                                    nroFatura = faturaVO.asString("NROFAT");
                                    vlrFatura = faturaVO.asBigDecimal("VLRFAT");
                                    BigDecimal codUsuFatura = faturaVO.asBigDecimal("CODUSUINC");
                                    Timestamp dhAlterFatura = faturaVO.asTimestamp("DHINC");

                                    if (faturaVO.asBigDecimal("CODUSUALT") != null) {
                                        codUsuFatura = faturaVO.asBigDecimal("CODUSUALT");
                                        dhAlterFatura = faturaVO.asTimestamp("DHALT");
                                    }

                                    String dhGerFin = TimeUtils.formataDDMMYYYYHHMMSS(dhAlterFatura);
                                    String strVlrTotalFatura = BigDecimalUtil.formatCurrency(vlrFatura, 2);
                                    String strVlrDesconto = BigDecimalUtil
                                            .formatCurrency(faturaVO.asBigDecimalOrZero("DESCONTO"), 2);
                                    String strVlrLiquido = BigDecimalUtil.formatCurrency(
                                            vlrFatura.subtract(faturaVO.asBigDecimalOrZero("DESCONTO")), 2);

                                    String historicoFin = (faturaVO.asClob("OBSFAT") != null)
                                            ? (String.valueOf(new String(faturaVO.asClob("OBSFAT"))) + "\n\n")
                                            : "";
                                    historicoFin = String.valueOf(historicoFin)
                                            + "Fatura de CTE lan\u00E7ada pelo usu\u00E1rio %s-%s no dia %s no valor total de R$ %s, com desconto de R$ %s, totalizando R$ %s.\n\nFatura referente aos CTe(s) com Nro \u00DAnico: %s";
                                    historicoFin = String.format(historicoFin,
                                            new Object[] { codUsuLogado, nomUsuLogado, dhGerFin, strVlrTotalFatura,
                                                    strVlrDesconto, strVlrLiquido, sbNuNotaCte.toString() });

                                    Element preferenciasCTeElem = EntradasCTeHelper.this
                                            .buildPreferenciaCTe(BigDecimal.ZERO);

                                    BigDecimal codEmpFatura = XMLUtils.getContentChildAsBigDecimal(preferenciasCTeElem,
                                            "codEmpFatura");
                                    BigDecimal codTipOperFatura = XMLUtils
                                            .getContentChildAsBigDecimal(preferenciasCTeElem, "codTipOperFatura");
                                    BigDecimal codBcoFatura = XMLUtils.getContentChildAsBigDecimal(preferenciasCTeElem,
                                            "codBcoFatura");
                                    BigDecimal codCtaBcoIntFatura = XMLUtils
                                            .getContentChildAsBigDecimal(preferenciasCTeElem, "codCtaBcoIntFatura");
                                    BigDecimal codTipTitFatura = XMLUtils
                                            .getContentChildAsBigDecimal(preferenciasCTeElem, "codTipTitFatura");
                                    BigDecimal codNatFatura = XMLUtils.getContentChildAsBigDecimal(preferenciasCTeElem,
                                            "codNatFatura");
                                    BigDecimal codCenCusFatura = XMLUtils
                                            .getContentChildAsBigDecimal(preferenciasCTeElem, "codCenCusFatura");

                                    DynamicVO topFaturaVO = ComercialUtils.getTipoOperacao(codTipOperFatura);

                                    DynamicVO finVO = (DynamicVO) EntradasCTeHelper.this.dwfEntityFacade
                                            .getDefaultValueObjectInstance("Financeiro");
                                    finVO.setProperty("NUFIN", null);
                                    finVO.setProperty("NUNOTA", null);
                                    finVO.setProperty("NUMNOTA", BigDecimal.ZERO);
                                    finVO.setProperty("CODEMP", codEmpFatura);
                                    finVO.setProperty("CODPARC", codParc);
                                    finVO.setProperty("CODBCO", codBcoFatura);
                                    finVO.setProperty("CODCTABCOINT", codCtaBcoIntFatura);
                                    finVO.setProperty("DTNEG", faturaVO.asTimestamp("DTEMISS"));
                                    finVO.setProperty("CODTIPTIT", codTipTitFatura);
                                    finVO.setProperty("CODCENCUS", codCenCusFatura);
                                    finVO.setProperty("CODNAT", codNatFatura);
                                    finVO.setProperty("CODTIPOPER", topFaturaVO.asBigDecimal("CODTIPOPER"));
                                    finVO.setProperty("DHTIPOPER", topFaturaVO.asTimestamp("DHALTER"));
                                    finVO.setProperty("ORIGEM", "F");
                                    finVO.setProperty("VLRDESDOB", vlrFatura);
                                    finVO.setProperty("VLRDESC", faturaVO.asBigDecimalOrZero("DESCONTO"));
                                    finVO.setProperty("RECDESP", BigDecimal.ONE.negate());
                                    finVO.setProperty("DTVENC", faturaVO.asTimestamp("DTVENC"));

                                    finVO.setProperty("HISTORICO", historicoFin);
                                    finVO.setProperty("NUMDUPL", BigDecimal.ONE);
                                    finVO.setProperty("LINHADIGITAVEL", faturaVO.asString("LINHADIGITAVEL"));
                                    finVO.setProperty("CODIGOBARRA", faturaVO.asString("CODBARRA"));
                                    finVO.setProperty("AD_NROFATURACTE", nroFatura);
                                    finVO.setProperty("AD_VLRFATURACTE", vlrFatura);

                                    finVO.setProperty("DHMOV", dhAlterFatura);
                                    finVO.setProperty("DTENTSAI", TimeUtils.clearTime(dhAlterFatura));
                                    finVO.setProperty("CODUSU", codUsuFatura);

                                    PersistentLocalEntity financeiro = EntradasCTeHelper.this.dwfEntityFacade
                                            .createEntity("Financeiro", (EntityVO) finVO);
                                    finVO = (DynamicVO) financeiro.getValueObject();

                                    BigDecimal nuFin = finVO.asBigDecimal("NUFIN");

                                    StringBuffer sbUpd = new StringBuffer();
                                    sbUpd.append("UPDATE AD_FATFRETELANC SET NUFIN = ").append(nuFin);
                                    sbUpd.append(" WHERE NROUNICOCTE IN(").append(sbNuNotaCte.toString()).append(")");

                                    NativeSql updFin = new NativeSql(jdbc);
                                    updFin.appendSql(sbUpd.toString());
                                    updFin.executeUpdate();

                                    sbResponse.append("</br></br>Fatura Gerada");
                                    String pk = "{\"NUFIN\":\"{0}\"}".replace("{0}", nuFin.toString());

                                    String appLink = "</br><a title=\"Abrir na Movimenta\u00E7\u00E3o Financeira\" href=\"/mge/system.jsp#app/{1}/{2}\" target=\"_top\"><u><b>{0} - Abrir na Movimenta\u00E7\u00E3o Financeira</b></u></a>"
                                            .replace("{0}", nuFin.toString());
                                    String url = appLink.replace("{1}", Base64Impl
                                            .encode("br.com.sankhya.fin.cad.movimentacaoFinanceira".getBytes()).trim());
                                    url = url.replace("{2}", Base64Impl.encode(pk.getBytes()).trim());

                                    sbResponse.append(url);
                                }
                            }
                        }

                        Element entity = new Element("retorno");
                        XMLUtils.addContentElement(entity, "RESPONSE", sbResponse.toString());

                        ctx.getBodyElement().addContent((Content) entity);
                    } finally {
                        JdbcWrapper.closeSession(jdbc);
                    }
                }
            });
        } finally {
            JapeSession.close(hnd);
        }
    }

    public void executeRollbackCTesProcessados(final ServiceContext ctx) throws Exception {

        final Element params = XMLUtils.getRequiredChild(ctx.getRequestBody(), "params");
        final String nuArquivos = XMLUtils.getRequiredAttributeAsString(params, "nuArquivos");
        final String[] arquivos = nuArquivos.trim().replaceAll("\\s+", "").split(",");
        final Collection<BigDecimal> nuArquivosList = new ArrayList<BigDecimal>();
        String[] array;
        for (int length = (array = arquivos).length, i = 0; i < length; ++i) {
            final String arquivo = array[i];
            final BigDecimal nuArquivo = BigDecimalUtil.valueOf(arquivo);
            nuArquivosList.add(nuArquivo);
        }
        this.executeProssRollback(nuArquivosList, nuArquivosList, false);
    }

    public Collection<BigDecimal> executeProssRollback(final Collection<BigDecimal> nuArquivosList,
            final Collection<BigDecimal> nuArquivosToRemove, final boolean removeAll) throws Exception {

        JapeSession.SessionHandle hnd = null;

        try {
            hnd = JapeSession.open();
            if (nuArquivosToRemove != null && nuArquivosToRemove.size() > 0) {
                for (final BigDecimal nuArquivo : nuArquivosToRemove) {
                    this.dwfEntityFacade.removeByCriteria(
                            new FinderWrapper("AD_FATFRETELANC", "this.NUARQUIVO = ?", new Object[] { nuArquivo }));
                    final Collection<PersistentLocalEntity> impXmlList = (Collection<PersistentLocalEntity>) this.dwfEntityFacade
                            .findByDynamicFinder(new FinderWrapper("ImportacaoXMLNotas", "this.NUARQUIVO = ?",
                                    new Object[] { nuArquivo }));
                    if (impXmlList != null && impXmlList.size() > 0) {
                        final PersistentLocalEntity persistentPortalImpXml = impXmlList.iterator().next();
                        final DynamicVO portalImpXmlVO = (DynamicVO) persistentPortalImpXml.getValueObject();
                        final String chaveAcesso = portalImpXmlVO.asString("CHAVEACESSO");
                        final BigDecimal nuNotaCte = portalImpXmlVO.asBigDecimalOrZero("NUNOTA");
                        final StringBuffer queryDeleteLgTemp = new StringBuffer("DELETE FROM LGNFENENCCTE_TEMP ");
                        queryDeleteLgTemp.append(" WHERE CHAVECTE = " + chaveAcesso);
                        this.executarUpdateQuery(queryDeleteLgTemp.toString());
                        this.dwfEntityFacade.removeByCriteria(
                                new FinderWrapper("AD_FRTDIVENTCTE", "this.CHAVECTE = ?",
                                        new Object[] { chaveAcesso }));
                        this.dwfEntityFacade.removeByCriteria(
                                new FinderWrapper("AD_LGNFENENCCTE", "this.CHAVECTE = ?",
                                        new Object[] { chaveAcesso }));
                        if (nuNotaCte.intValue() > 0) {
                            this.dwfEntityFacade.removeByCriteria(
                                    new FinderWrapper("CabecalhoNota", "this.NUNOTA = ?", new Object[] { nuNotaCte }));
                        }
                        portalImpXmlVO.setProperty("AD_CODUSURECEB", (Object) null);
                        portalImpXmlVO.setProperty("AD_DHUSURECEB", (Object) null);
                        portalImpXmlVO.setProperty("CODUSUPROC", (Object) null);
                        portalImpXmlVO.setProperty("DHPROCESS", (Object) null);
                        portalImpXmlVO.setProperty("STATUS", (Object) BigDecimal.ZERO);
                        persistentPortalImpXml.setValueObject((EntityVO) portalImpXmlVO);
                    }
                }
            }
            if (removeAll) {
                nuArquivosList.removeAll(nuArquivosToRemove);
            }
            return nuArquivosList;

        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }
    }

    public Element buildPreferenciaCTe(final BigDecimal codUsuario) throws Exception {

        JapeSession.SessionHandle hnd = null;
        try {
            hnd = JapeSession.open();
            final Element config = ConfiguracaoRecursoHelper
                    .getConfigAsElement("br.com.sankhya.handz.entrada.de.cte.social.config.pref.cte", codUsuario);
            if (config != null) {
                return this.getConfigPrefCTe(config);
            }
            return null;

        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }
    }

    private Element getConfigPrefCTe(final Element config) {
        final Element _configPrefCTe = new Element("paramsCte");
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipOpCte",
                (Object) XMLUtils.getContentChildAsString(config, "codTipOpCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipOpCteOS",
                (Object) XMLUtils.getContentChildAsString(config, "codTipOpCteOS"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codBancoCte",
                (Object) XMLUtils.getContentChildAsString(config, "codBancoCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codNatCte",
                (Object) XMLUtils.getContentChildAsString(config, "codNatCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipTitCte",
                (Object) XMLUtils.getContentChildAsString(config, "codTipTitCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codCenterResultCte",
                (Object) XMLUtils.getContentChildAsString(config, "codCenterResultCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codBankAccountCte",
                (Object) XMLUtils.getContentChildAsString(config, "codBankAccountCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codProjectCte",
                (Object) XMLUtils.getContentChildAsString(config, "codProjectCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "tipoDataCte",
                (Object) XMLUtils.getContentChildAsString(config, "tipoDataCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "obtencaoCFOP",
                (Object) XMLUtils.getContentChildAsString(config, "obtencaoCFOP"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "importaCabCTe",
                (Object) XMLUtils.getContentChildAsString(config, "importaCabCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "tipoImportacaoCabCte",
                (Object) XMLUtils.getContentChildAsString(config, "tipoImportacaoCabCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipOperCabCTe",
                (Object) XMLUtils.getContentChildAsString(config, "codTipOperCabCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipOperCabCTeInter",
                (Object) XMLUtils.getContentChildAsString(config, "codTipOperCabCTeInter"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipNegCabCTe",
                (Object) XMLUtils.getContentChildAsString(config, "codTipNegCabCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codServCabCTe",
                (Object) XMLUtils.getContentChildAsString(config, "codServCabCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "tipoBuscaPedFrete",
                (Object) XMLUtils.getContentChildAsString(config, "tipoBuscaPedFrete"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "permiteSelectParceiroMesmoCnpjCte",
                (Object) XMLUtils.getContentChildAsString(config, "permiteSelectParceiroMesmoCnpjCte"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codCenCusCabCTe",
                (Object) XMLUtils.getContentChildAsString(config, "codCenCusCabCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codNatCabCTe",
                (Object) XMLUtils.getContentChildAsString(config, "codNatCabCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codProjCabCTe",
                (Object) XMLUtils.getContentChildAsString(config, "codProjCabCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "copiaRateioPedFrete",
                (Object) XMLUtils.getContentChildAsString(config, "copiaRateioPedFrete"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "copiaCompradorPedFrete",
                (Object) XMLUtils.getContentChildAsString(config, "copiaCompradorPedFrete"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "copiaCotacaoPedFrete",
                (Object) XMLUtils.getContentChildAsString(config, "copiaCotacaoPedFrete"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "copiaObsPedFrete",
                (Object) XMLUtils.getContentChildAsString(config, "copiaObsPedFrete"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "copiaObsItemPedFrete",
                (Object) XMLUtils.getContentChildAsString(config, "copiaObsItemPedFrete"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "exigeVinculoNota",
                (Object) XMLUtils.getContentChildAsString(config, "exigeVinculoNota"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "exigePedFrete",
                (Object) XMLUtils.getContentChildAsString(config, "exigePedFrete"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "exigeCteComplementado",
                (Object) XMLUtils.getContentChildAsString(config, "exigeCteComplementado"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "vinculaNotaNaoEletronica",
                (Object) XMLUtils.getContentChildAsString(config, "vinculaNotaNaoEletronica"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "aceitaEntradaCTeComNFeNaoEncontrada",
                (Object) XMLUtils.getContentChildAsString(config, "aceitaEntradaCTeComNFeNaoEncontrada"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "criterioRateio",
                (Object) XMLUtils.getContentChildAsString(config, "criterioRateio"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "tolerancia",
                (Object) XMLUtils.getContentChildAsString(config, "tolerancia"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipOpCteEmisPropria",
                (Object) XMLUtils.getContentChildAsString(config, "codTipOpCteEmisPropria"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipNegEmisPropria",
                (Object) XMLUtils.getContentChildAsString(config, "codTipNegEmisPropria"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codServCTe",
                (Object) XMLUtils.getContentChildAsString(config, "codServCTe"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "importarCTeDocAnterior",
                (Object) XMLUtils.getContentChildAsString(config, "importarCTeDocAnterior"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipNegDocAnterior",
                (Object) XMLUtils.getContentChildAsString(config, "codTipNegDocAnterior"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTopDocAnteriorSubContratacao",
                (Object) XMLUtils.getContentChildAsString(config, "codTopDocAnteriorSubContratacao"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTopDocAnteriorRedespacho",
                (Object) XMLUtils.getContentChildAsString(config, "codTopDocAnteriorRedespacho"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTopDocAnteriorRedespachoInter",
                (Object) XMLUtils.getContentChildAsString(config, "codTopDocAnteriorRedespachoInter"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codEmpFatura",
                (Object) XMLUtils.getContentChildAsString(config, "codEmpFatura"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipOperFatura",
                (Object) XMLUtils.getContentChildAsString(config, "codTipOperFatura"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codBcoFatura",
                (Object) XMLUtils.getContentChildAsString(config, "codBcoFatura"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codCtaBcoIntFatura",
                (Object) XMLUtils.getContentChildAsString(config, "codCtaBcoIntFatura"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codTipTitFatura",
                (Object) XMLUtils.getContentChildAsString(config, "codTipTitFatura"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codNatFatura",
                (Object) XMLUtils.getContentChildAsString(config, "codNatFatura"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "codCenCusFatura",
                (Object) XMLUtils.getContentChildAsString(config, "codCenCusFatura"));
        XMLUtils.addCDATAContentElementIfNotEmpty(_configPrefCTe, "vlrToleranciaDiffFreteCalc",
                (Object) XMLUtils.getContentChildAsString(config, "vlrToleranciaDiffFreteCalc"));
        return _configPrefCTe;
    }

    private void executarUpdateQuery(final String query) throws Exception {
        JapeSession.SessionHandle hnd = null;
        NativeSql sql = null;
        JdbcWrapper jdbc = null;
        try {
            hnd = JapeSession.open();
            jdbc = EntityFacadeFactory.getDWFFacade().getJdbcWrapper();
            sql = new NativeSql(jdbc);
            sql.appendSql(query);
            sql.executeUpdate();
        } finally {
            NativeSql.releaseResources(sql);
            JdbcWrapper.closeSession(jdbc);
            JapeSession.close(hnd);
        }
        NativeSql.releaseResources(sql);
        JdbcWrapper.closeSession(jdbc);
    }

    private String getCNPJFromSource(final Element infCte, final String source) throws Exception {
        String cpfCnpj = "";
        final Element elem = XMLUtils.SimpleXPath.selectSingleNode(infCte, source);
        if (elem != null) {
            cpfCnpj = XMLUtils.getContentChildAsString(elem, "CNPJ");
            if (cpfCnpj == null) {
                cpfCnpj = XMLUtils.getContentChildAsString(elem, "CPF");
            }
        }
        return StringUtils.getNullAsEmpty(cpfCnpj);
    }

    private NativeSql buildNotasVinculadasAoCTe(final JdbcWrapper jdbc) {
        final NativeSql query = new NativeSql(jdbc);
        query.appendSql("SELECT * FROM AD_VWNFVINCTESC ");
        query.appendSql(" WHERE CHAVECTE = :CHAVECTE");
        query.setReuseStatements(true);
        return query;
    }

    public void makeChaveAcessoSession(final ServiceContext ctx, final String arquivoName, final byte[] bytesArquivo,
            final String name) throws Exception {

        JapeSession.SessionHandle hnd = null;

        try {
            hnd = JapeSession.open();
            String mimeType = null;
            if (name.toUpperCase().endsWith(".PDF")) {
                mimeType = "application/pdf";
            } else if (name.toUpperCase().endsWith(".DOC")) {
                mimeType = "application/msword";
            } else if (name.toUpperCase().endsWith(".DOCX")) {
                mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            } else if (name.toUpperCase().endsWith(".XLS")) {
                mimeType = "application/vnd.ms-excel";
            } else {
                if (!name.toUpperCase().endsWith(".XLSX")) {
                    throw new Exception("Tipo de arquivo n\u00e3o suportado!");
                }
                mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            }
            final SessionFile sessionFile = SessionFile.createSessionFile(name, mimeType, bytesArquivo);
            final HttpSession session = MGESession.getSessaoPai(ctx.getHttpRequest().getSession());
            final String chave = "ARQUIVO_" + UIDGenerator.getNextID();
            session.setAttribute(chave, (Object) sessionFile);
            final Element chaveAnexo = new Element("chave");
            chaveAnexo.setAttribute("mimeType", mimeType);
            chaveAnexo.setAttribute("valor", chave);
            chaveAnexo.setAttribute("bytesToImg", Base64Impl.encode(bytesArquivo));
            ctx.getBodyElement().addContent((Content) chaveAnexo);
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            JapeSession.close(hnd);
        }
    }

    public void desfazerCteLido(final ServiceContext ctx) throws Exception {

        final EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        final JsonObject requestBody = ctx.getJsonRequestBody();
        final JsonObject paramsObj = JsonUtils.getJsonObject(requestBody, "params");
        final String chavesAccesso = JsonUtils.getString(paramsObj, "chavesAcesso");
        final String[] chavesAccessoSplit = chavesAccesso.trim().replaceAll("\\s+", "").split(",");
        String[] array;
        for (int length = (array = chavesAccessoSplit).length, i = 0; i < length; ++i) {
            final String chaveAcesso = array[i];
            final Collection<DynamicVO> xml = (Collection<DynamicVO>) dwfEntityFacade.findByDynamicFinderAsVO(
                    new FinderWrapper("ImportacaoXMLNotas", "this.CHAVEACESSO = ?", new Object[] { chaveAcesso }));
            if (xml != null && xml.size() > 0) {
                final DynamicVO xmlVO = xml.iterator().next();
                final BigDecimal nuArquivo = xmlVO.asBigDecimal("NUARQUIVO");
                dwfEntityFacade.removeByCriteria(
                        new FinderWrapper("AD_FATFRETELANC", "this.NUARQUIVO = ?", new Object[] { nuArquivo }));
            }
            final StringBuffer queryDeleteLgTemp = new StringBuffer("DELETE FROM LGNFENENCCTE_TEMP ");
            queryDeleteLgTemp.append(" WHERE CHAVECTE = " + chaveAcesso);
            this.executarUpdateQuery(queryDeleteLgTemp.toString());
            dwfEntityFacade.removeByCriteria(
                    new FinderWrapper("AD_FRTDIVENTCTE", "this.CHAVECTE = ?", new Object[] { chaveAcesso }));
            dwfEntityFacade.removeByCriteria(
                    new FinderWrapper("AD_LGNFENENCCTE", "this.CHAVECTE = ?", new Object[] { chaveAcesso }));
        }

    }

    public void removerFatura(final ServiceContext ctx) throws Exception {

        final EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        final JsonObject requestBody = ctx.getJsonRequestBody();
        final JsonObject paramsObj = JsonUtils.getJsonObject(requestBody, "params");
        final String nuArquivos = JsonUtils.getString(paramsObj, "nuArquivos");
        final String[] nuArquivosSplit = nuArquivos.trim().replaceAll("\\s+", "").split(",");
        String whereXmlCte = "this.NUARQUIVO IN(";
        boolean virgula = false;
        String[] array;
        for (int length = (array = nuArquivosSplit).length, i = 0; i < length; ++i) {
            final String strNuArquivo = array[i];
            if (virgula) {
                whereXmlCte = String.valueOf(whereXmlCte) + ", ";
            }
            whereXmlCte = String.valueOf(whereXmlCte) + strNuArquivo.trim();
            virgula = true;
        }
        whereXmlCte = String.valueOf(whereXmlCte) + ")";
        final FinderWrapper finderFaturas = new FinderWrapper("AD_FATFRETELANC", whereXmlCte);
        dwfEntityFacade.removeByCriteria(finderFaturas);

    }

    protected Namespace getNamespace() {
        return ConstantsCTe.NAMESPACE_CTE;
    }

    private class DadosPapelCTe {
        String cnpj;
        String papel;
    }

    public void validarExclusaoNFRecebidas(br.com.sankhya.ws.ServiceContext ctx) throws Exception {
        // TODO: Implementar logica real.
        System.out.println("EntradasCTeHelper: validarExclusaoNFRecebidas chamado (stub).");
    }
}
