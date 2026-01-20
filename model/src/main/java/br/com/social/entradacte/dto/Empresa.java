package br.com.social.entradacte.dto;

import br.com.sankhya.jape.vo.DynamicVO;

import java.math.BigDecimal;

public class Empresa {
    public final BigDecimal codigo;

    private final int hash;

    public final String nomeFantasia;

    public String cgc;

    public String ambienteNFe;

    public String ambienteCTe;

    public String uf;

    public String tipoEnvioNFe;

    public String tipoEnvioCTe;

    public int versaoNFe;

    public int versaoCTe;

    public Empresa(DynamicVO empresaVO) {
        this.codigo = empresaVO.asBigDecimal("CODEMP");
        this.nomeFantasia = empresaVO.asString("NOMEFANTASIA");
        this.cgc = empresaVO.asString("CGC");
        this.ambienteNFe = empresaVO.asString("EmpresaFinanceiro.NFE");
        this.ambienteCTe = empresaVO.asString("EmpresaFinanceiro.TPAMBCTE");
        this.uf = empresaVO.asString("Cidade.UnidadeFederativa.UF");
        this.tipoEnvioNFe = empresaVO.asString("EmpresaFinanceiro.TIPOENVIONFE");
        this.tipoEnvioCTe = empresaVO.asString("EmpresaFinanceiro.TIPOENVIOCTE");
        this.versaoNFe = empresaVO.asInt("EmpresaFinanceiro.VERSAONFE");
        this.versaoCTe = empresaVO.asInt("EmpresaFinanceiro.VERSAOCTE");
        this.hash = this.codigo.hashCode();
    }

    public boolean equals(Object obj) {
        if (obj == null)
            return false;
        return (obj instanceof Empresa && this.codigo.equals(((Empresa)obj).codigo));
    }

    public int hashCode() {
        return this.hash;
    }

    public String toString() {
        return "[" + this.codigo + " - " + this.nomeFantasia + "]";
    }
}
