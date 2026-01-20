# Documentação Técnica - Entrada CTE Social

## 1. Visão Geral
Este documento descreve as customizações, serviços e interfaces desenvolvidas para o módulo de Entrada de CTe (Conhecimento de Transporte Eletrônico) da Social. O módulo visa automatizar e validar a importação, leitura e processamento de CTes a partir de arquivos XML e integração com o portal de importação.

## 2. Estrutura de Dados

### 2.1. Tabelas Adicionais
Foram identificadas as seguintes tabelas customizadas utilizadas pelo módulo:

*   **AD_FATFRETELANC**: Tabela responsável por armazenar os dados das faturas de frete lançadas/processadas.
    *   `NUARQUIVO` (Número do Arquivo)
    *   `CHAVECTE` (Chave de Acesso do CTe)
    *   `DTEMISS` (Data de Emissão)
    *   `DTVENC` (Data de Vencimento)
    *   `NROFAT` (Número da Fatura)
    *   `CODBCO` (Código do Banco)
    *   `DIFCOBMAIOR` (Diferença de Cobrança a Maior)
    *   `VLRFAT` (Valor da Fatura)
    *   `DESCONTO` (Valor do Desconto)
    *   `CODBARRA` (Código de Barras)
    *   `LINHADIGITAVEL` (Linha Digitável do Boleto)
    *   `VLRTOTALCTE` (Valor Total do CTe)
    *   `OBSFAT` (Observações da Fatura)
    *   `DHALT` / `CODUSUALT` (Dados de Alteração)
    *   `DHINC` / `CODUSUINC` (Dados de Inclusão)

*   **AD_FRTDIVENTCTE**: Tabela para registro de divergências de frete identificadas durante o processo.

### 2.2. Campos Adicionais em Tabelas Nativas
*   **TGFPAR (Parceiro)**:
    *   `AD_PAGCOBFRETE`: Campo para definir o prazo de pagamento da fatura de frete associado à transportadora.

## 3. Telas e Interfaces

### 3.1. Acesso à Rotina
A rotina pode ser acessada através do seguinte caminho no menu do sistema:
*   **Comercial > Rotinas > Entrada de CTE - (Novo)**

### 3.2. Tela Principal
*   **EntradaCTe (HTML5)**: Interface principal para gerenciamento e visualização dos CTes.
    *   **Painel de Filtros**: Permite filtrar por Período de Emissão/Recebimento, Número da Nota, Empresa, Fornecedor, Cliente, CFOP, Transportadora e Chaves de Acesso (CTe/NFe).
    *   **Grids de Dados**:
        *   **CTe Recebido**: Exibe os CTes já processados/recebidos, alimentado pela view `AD_VWCTERECEBIDO`.
        *   **CTe a Receber**: Exibe os CTes previstos ou importados que ainda aguardam processamento, alimentado pela view `AD_VWCTEARECEBER`.
    *   **Ações Principais**:
        *   *Ler Chave CTe*: Inicia a validação e entrada manual de um CTe.
        *   *Download XML*: Baixa o arquivo XML dos registros selecionados.
        *   *Ocorrências Transporte*: Acessa o gestor de ocorrências.
        *   *Configurações*: Ajustes de parâmetros da rotina.
        *   *Anexos*: Visualiza documentos anexos.
        *   *Abrir Central*: Redireciona para a Central de Notas.

## 4. Views de Banco de Dados (Visualizações)
O sistema utiliza views específicas para alimentar as grades de dados da tela principal, consolidando informações de diversas tabelas nativas e customizadas:

*   **AD_VWCTERECEBIDO**: View responsável por listar os CTes que já foram validados e processados pelo sistema (Status "Recebido").
*   **AD_VWCTEARECEBER**: View que lista os CTes importados (via Portal ou arquivo) que ainda pendem de processamento ou validação final (Status "A Receber").

### 3.3. Popups e Funcionalidades Auxiliares
O módulo conta com diversas janelas modais (Popups) para ações específicas:
*   **PopUpAnexosCTe**: Visualização de anexos vinculados ao CTe.
*   **PopUpConfiguracao**: Configurações gerais da rotina de importação.
*   **PopUpFaturaFretesLancados**: Listagem e conferência de faturas de fretes já lançadas.
*   **PopUpFreteForaCombinado**: Tratamento de fretes com valores fora do combinado/tabela.
*   **PopUpLerChaveCTe**: Interface para leitura manual ou validação da chave de acesso do CTe (inclui campos para digitação de linha digitável e validação de financeiros).
*   **PopUpNFeNaoEncontradas**: Exibição de Notas Fiscais referenciadas no CTe que não foram encontradas no sistema.
*   **PopUpOcorrenciasTransporte**: Gestão de ocorrências registradas durante o transporte.
*   **PopUpProcessamentoXML**: Log e status do processamento dos arquivos XML.
*   **PopUpVisualizarDadosXml**: Visualização formatada dos dados brutos do XML do CTe.

## 5. Serviços e API (Backend)
Os serviços são disponibilizados através da classe controladora `EntradasCTeSP` (Service Name).

### 5.1. Métodos Principais (`EntradasCTeController`)

*   **ocorrenciasDeTransporte**: Processa e consulta ocorrências de transporte vinculadas.
*   **lerChaveCTe**: Realiza a leitura inicial e validação dos dados de um CTe a partir de sua chave ou arquivo.
*   **finalizarLeituraChaveCTe**: Conclui o processo de leitura da chave, realizando as validações financeiras (vencimento, valores, linha digitável) e persistindo os dados da fatura na tabela `AD_FATFRETELANC`.
    *   *Nota Técnica*: Este serviço utiliza gerenciamento manual de transação Jape para garantir atomicidade e evitar conflitos com o container EJB.
*   **downloadXML**: Prepara e realiza o download do XML do CTe (geralmente compactado).
*   **visualizarDadosXML**: Retorna a estrutura do XML parseada para visualização em tela.
*   **processarCTes**: Executa o processamento em lote dos CTes selecionados, realizando a importação efetiva e lançamentos financeiros/fiscais no ERP.
    *   *Validações*: Verifica duplicidade, notas vinculadas, pedidos de compra e divergências de valores.
*   **visualizarAnexo**: Recupera e exibe anexos do sistema vinculados ao CTe.
*   **desfazerCteLido**: Reverte o status de um CTe lido, permitindo novo processamento.
*   **removerFatura**: Exclui o registro de fatura (`AD_FATFRETELANC`) associado a um CTe.
*   **executeRollbackCTesProcessados**: Realiza o estorno de um CTe já processado no sistema.
*   **validarExclusaoNFRecebidas**: Verifica se há impedimentos para a exclusão de notas fiscais recebidas vinculadas aos CTes.

## 6. Observações Técnicas
*   **Tecnologia**: Java (Backend/Model) e HTML5/AngularJS (Frontend/VC).
*   **Transações**: A maioria dos métodos utiliza transação gerenciada pelo container (`REQUIRED`), com exceção de `finalizarLeituraChaveCTe` e `processarCTes` que possuem tratamentos específicos (`NOT_SUPPORTED` ou manual) para controle fino de sessões e conexões JDBC.
*   **Logs**: O sistema utiliza uma classe utilitária `RegistrarLog` para persistência de erros e exceções, facilitando o diagnóstico.
