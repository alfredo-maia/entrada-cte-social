package br.com.social.entradacte.log;

import br.com.sankhya.jape.core.JapeSession;
import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.jape.wrapper.JapeFactory;
import br.com.sankhya.jape.wrapper.JapeWrapper;
import br.com.sankhya.modelcore.MGEModelException;
import com.sankhya.util.TimeUtils;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;

public class RegistrarLog {

    public static void gravar_erro(Exception erro) {

        JapeSession.SessionHandle hnd = null;

        try {

            hnd = JapeSession.open();
            JapeSession.execWithAutonomousTX(new JapeSession.NewTXBody() {
                public Object run() throws Exception {

                    StringWriter sw = new StringWriter();
                    PrintWriter pw = new PrintWriter(sw);
                    erro.printStackTrace(pw);
                    System.out.println(sw.toString());

                    JapeWrapper logDAO = JapeFactory.dao("DM_LogDevSocial");
                    DynamicVO save = logDAO.create()
                        .set("LOG", sw.toString().toCharArray())
                        .set("DATA", TimeUtils.getNow())
                        .set("MENSAGEM", erro.getMessage())
                        .set("LINHA", BigDecimal.ZERO)
                        .set("CAUSA", erro.getLocalizedMessage())
                        .save();

                    return null;
                }
            });

        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            JapeSession.close(hnd);
        }

    }
}
