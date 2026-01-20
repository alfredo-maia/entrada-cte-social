angular
    .module('EntradaCTeApp')
    .controller('PopUpConfiguracaoController', ['$scope', 'data', '$popupInstance', 'i18n', 'MessageUtils', 'StringUtils', 'NumberUtils',
        function ($scope, data, $popupInstance, i18n, MessageUtils, StringUtils, NumberUtils) {
            
            var self = this;

            var _config;

            const FINANCEIRO = "I";
			const CONHECIMENTO_TRANS_ROD_ELETRONICO = "57";
			const CONHECIMENTO_TRANS_ROD_ELETRONICO_OS = "67";
			const CONHECIMENTO_TRANS_ROD_CARGAS = "8";
            const DEFAULT_OPC_CABCTE = "F";

            self.codTipOp;
            self.codTipOpCteOS;
            self.codBanco;
            self.codNat;
            self.codTipTit;
            self.codCenterResult;
            self.codBankAccount;
            self.codProject;
			self.codEmpFatura;
			self.codTipOperFatura;
            
			self.comboDatas = "N";
            self.comboObtencaoCFOP;
            self.optionsComboObtencaoCFOP = [
                {data: "C",value: i18n("Comercial.ImportacaoXMLNotas.cbConversaoCFOP")},
                {data: "T",value: i18n("Comercial.ImportacaoXMLNotas.cbCFOPdaTOP")}
            ];

            self.importaCabCTe = false;
            self.comboTipoImportacaoCabCte;
            self.optionsComboTipoImportacaoCabCte = [
                {data: "F",value: i18n("Comercial.ImportacaoXMLNotas.opcTipoDeImportacaoFin")},
                {data: "C",value: i18n("Comercial.ImportacaoXMLNotas.opcTipoDeImportacaoCab")}
            ];
            self.codTipOperCabCTe;
            self.codTipOperCabCTeInter;
            self.codTipNegCabCTe;
            self.codServCabCTe;
            self.comboBuscaPedFrete;
            self.optionsComboBuscaPedFrete = [
                {data: "",value: i18n("Comercial.ImportacaoXMLNotas.opcBuscaPedFretePorNroUnicoPedFrete")},
                {data: "A",value: i18n("Comercial.ImportacaoXMLNotas.opcBuscaPedFretePorNroUnicoOuManual")},
                {data: "B",value: i18n("Comercial.ImportacaoXMLNotas.opcBuscaPedFretePorParcVlrOuManual")},
                {data: "C",value: i18n("Comercial.ImportacaoXMLNotas.opcBuscaPedFretePorParcVlrOuNroUnicoOuManual")},
                {data: "D",value: i18n("Comercial.ImportacaoXMLNotas.opcBuscaPedFretePorNroUnicoOuParcVlrOuManual")}
            ];
            self.comboCodCenCusCabCTe;
            self.optionsComboCodCenCusCabCTe = [
                {data: "F",value: i18n("Comercial.ImportacaoXMLNotas.lblUsaOpcFinanceiro")},
                {data: "P",value: i18n("Comercial.ImportacaoXMLNotas.lblUsaOpcPedMod")}
            ];
            self.comboCodNatCabCTe;
            self.optionsComboCodNatCabCTe = [
                {data: "F",value: i18n("Comercial.ImportacaoXMLNotas.lblUsaOpcFinanceiro")},
                {data: "P",value: i18n("Comercial.ImportacaoXMLNotas.lblUsaOpcPedMod")}
            ];
            self.comboCodProjCabCTe;
            self.optionsComboCodProjCabCTe = [
                {data: "F",value: i18n("Comercial.ImportacaoXMLNotas.lblUsaOpcFinanceiro")},
                {data: "P",value: i18n("Comercial.ImportacaoXMLNotas.lblUsaOpcPedMod")}
            ];
            self.copiaRateioPedFrete = false;
            self.copiaCompradorPedFrete = false;
            self.copiaCotacaoPedFrete = false;
            self.copiaObsPedFrete = false;
            self.copiaObsItemPedFrete = false;

            self.comboExigeVinculoNota;
            self.optionsComboExigeVinculoNota = [
                {data: "N",value: i18n("Comercial.ImportacaoXMLNotas.lblCTeNaoExigeVinculoNota")},
                {data: "S",value: i18n("Comercial.ImportacaoXMLNotas.lblCTeExigeVinculoNota")},
                {data: "C",value: i18n("Comercial.ImportacaoXMLNotas.lblCTeExigeVinculoNotaConfirmada")}
            ];
            self.exigePedFrete = false;
            self.exigeCteComplementado = false;
            self.vinculaNotaNaoEletronica = false;
            self.vincularCTeComplOrigem = false;
            self.aceitaEntradaCTeComNFeNaoEncontrada = false;

            self.comboCriterioRateio;
            self.optionsComboCriterioRateio = [
                {data: "V",value: i18n("Comercial.ImportacaoXMLNotas.itemValor")},
                {data: "P",value: i18n("Comercial.ImportacaoXMLNotas.itemPeso")}
            ];
			
            self.tolerancia;
			self.vlrToleranciaDiffFreteCalc;

            self.comboMovPrioriVinChaveDuplic = "";
            self.optionsComboMovPrioriVinChaveDuplic = [
                {data: "",value: i18n("Comercial.ImportacaoXMLNotas.lblCTeNaoPrioriza")},
                {data: "V",value: i18n("Comercial.ImportacaoXMLNotas.lblCTeVenda")},
                {data: "C",value: i18n("Comercial.ImportacaoXMLNotas.lblCTeCompra")}
            ];

            self.habilitaCamposCabCTeTerceiros = habilitaCamposCabCTeTerceiros;
            self.setEnableExigePedFrete = setEnableExigePedFrete;
            self.getCriteriaTipoOp = getCriteriaTipoOp;
			self.getCriteriaTipoOpCteOS = getCriteriaTipoOpCteOS;
			self.getCriteriaTipoOperacaoFatura = getCriteriaTipoOperacaoFatura;

            $scope.$success = saveConfig;

            init();

            function init(){
                _config = data.configPrefCTe;
                loadConfig();
            }

            function loadConfig(){

                if (_config != null) {
					self.codTipOp = _config?.codTipOpCte?.$;
					self.codTipOpCteOS = _config?.codTipOpCteOS?.$;
					self.codBanco = _config?.codBancoCte?.$;
					self.codNat = _config?.codNatCte?.$;
					self.codTipTit = _config?.codTipTitCte?.$;
					self.codCenterResult = _config?.codCenterResultCte?.$;
					self.codBankAccount = _config?.codBankAccountCte?.$;
					self.codProject = _config?.codProjectCte?.$;
					
					self.vincularCTeComplOrigem = (!StringUtils.isEmpty(_config?.vincularCTeComplOrigem?.$) && _config.vincularCTeComplOrigem.$ == "true") ? "true" : "false";
					
					if(StringUtils.isEmpty(_config?.tipoDataCte?.$)){
						self.comboDatas = "N";
					}else{
						self.comboDatas = _config.tipoDataCte.$;
					}

					if(StringUtils.isEmpty(_config?.obtencaoCFOP?.$)){
						self.comboObtencaoCFOP = "C";
					}else{
						self.comboObtencaoCFOP = _config.obtencaoCFOP.$;
					}

					if(!StringUtils.isEmpty(_config?.importaCabCTe)){
						self.importaCabCTe = String(_config.importaCabCTe.$) == "false" ? false : true;
						self.comboTipoImportacaoCabCte = (StringUtils.isEmpty(_config?.tipoImportacaoCabCte?.$) ? "F" : _config.tipoImportacaoCabCte.$);
						self.codTipOperCabCTe = _config?.codTipOperCabCTe?.$ ? _config.codTipOperCabCTe.$ : null;
						self.codTipOperCabCTeInter = _config?.codTipOperCabCTeInter?.$ ? _config.codTipOperCabCTeInter.$ : null;
						self.codTipNegCabCTe = _config?.codTipNegCabCTe?.$ ? _config.codTipNegCabCTe.$ : null;
						self.codServCabCTe = _config?.codServCabCTe?.$ ? _config.codServCabCTe.$ : null;
						self.comboBuscaPedFrete = (StringUtils.isEmpty(_config?.tipoBuscaPedFrete?.$) ? "" : _config.tipoBuscaPedFrete.$);

						self.comboCodCenCusCabCTe = (StringUtils.isEmpty(_config?.codCenCusCabCTe?.$) ? DEFAULT_OPC_CABCTE : _config.codCenCusCabCTe.$);
						self.comboCodNatCabCTe = (StringUtils.isEmpty(_config?.codNatCabCTe?.$) ? DEFAULT_OPC_CABCTE : _config.codNatCabCTe.$);
						self.comboCodProjCabCTe = (StringUtils.isEmpty(_config?.codProjCabCTe?.$) ? DEFAULT_OPC_CABCTE : _config.codProjCabCTe.$);
						
						self.copiaRateioPedFrete = (!StringUtils.isEmpty(_config?.copiaRateioPedFrete?.$) && String(_config.copiaRateioPedFrete.$) == "true");
						self.copiaCompradorPedFrete = (!StringUtils.isEmpty(_config?.copiaCompradorPedFrete?.$) && String(_config.copiaCompradorPedFrete.$) == "true"); 
						self.copiaCotacaoPedFrete = (!StringUtils.isEmpty(_config?.copiaCotacaoPedFrete?.$) && String(_config.copiaCotacaoPedFrete.$) == "true");
						self.copiaObsPedFrete = (!StringUtils.isEmpty(_config?.copiaObsPedFrete?.$) && String(_config.copiaObsPedFrete.$) == "true");
						self.copiaObsItemPedFrete = (!StringUtils.isEmpty(_config?.copiaObsItemPedFrete?.$) && String(_config.copiaObsItemPedFrete.$) == "true");
					}

					if (StringUtils.isEmpty(_config?.movPrioriVinChaveDuplic?.$)) { 
						self.comboMovPrioriVinChaveDuplic = "";
					} else {
						self.comboMovPrioriVinChaveDuplic = _config.movPrioriVinChaveDuplic.$;
					}

					if (StringUtils.isEmpty(_config?.exigeVinculoNota?.$)) {
						self.comboExigeVinculoNota = "N";
					} else {
						if (_config.exigeVinculoNota.$.toString() == "true") {
							_config.exigeVinculoNota.$ = "S";
						} else if (_config.exigeVinculoNota.$.toString() == "false") {
							_config.exigeVinculoNota.$ = "N";
						}
						self.comboExigeVinculoNota = _config.exigeVinculoNota.$;
					}

					if(StringUtils.isEmpty(_config?.exigePedFrete?.$)){
						self.exigePedFrete = false;
					} else {
						self.exigePedFrete = _config.exigePedFrete.$.toString() == "true"; 
					}

					if(StringUtils.isEmpty(_config?.exigeCteComplementado?.$)){
						self.exigeCteComplementado = false;
					} else {
						self.exigeCteComplementado = _config.exigeCteComplementado.$.toString() == "true";
					}	
					
					if(StringUtils.isEmpty(_config?.vinculaNotaNaoEletronica?.$)){
						self.vinculaNotaNaoEletronica = false;
					} else {
						self.vinculaNotaNaoEletronica = _config.vinculaNotaNaoEletronica.$.toString() == "true"; 
					}

                    self.aceitaEntradaCTeComNFeNaoEncontrada = _config.aceitaEntradaCTeComNFeNaoEncontrada.$.toString() == "true"; 
					
					if(StringUtils.isEmpty(_config?.criterioRateio?.$)){
						self.comboCriterioRateio = "V";
					}else{
						self.comboCriterioRateio = _config.criterioRateio.$;
					}

					if(StringUtils.isEmpty(_config?.tolerancia?.$)){
						self.tolerancia = "0.00";
					}else{
						self.tolerancia = NumberUtils.stringToNumber(_config.tolerancia.$);
					}

					self.codEmpFatura = _config?.codEmpFatura?.$ ? _config.codEmpFatura.$ : null;
					self.codTipOperFatura = _config?.codTipOperFatura?.$ ? _config.codTipOperFatura.$ : null;
					self.codBcoFatura = _config?.codBcoFatura?.$ ? _config.codBcoFatura.$ : null;
					self.codCtaBcoIntFatura = _config?.codCtaBcoIntFatura?.$ ? _config.codCtaBcoIntFatura.$ : null;
					self.codTipTitFatura = _config?.codTipTitFatura?.$ ? _config.codTipTitFatura.$ : null;
					self.codNatFatura = _config?.codNatFatura?.$ ? _config.codNatFatura.$ : null;
					self.codCenCusFatura = _config?.codCenCusFatura?.$ ? _config.codCenCusFatura.$ : null;

					if(StringUtils.isEmpty(_config?.vlrToleranciaDiffFreteCalc?.$)){
						self.vlrToleranciaDiffFreteCalc = "0.00";
					}else{
						self.vlrToleranciaDiffFreteCalc = NumberUtils.stringToNumber(_config.vlrToleranciaDiffFreteCalc.$);
					}
				}

                habilitaCamposCabCTeTerceiros();
                setEnableExigePedFrete();
            }

            function habilitaCamposCabCTeTerceiros(){
				let isSelected = self.importaCabCTe;
				
				self.comboTipoImportacaoCabCteEnabled = isSelected;
				self.codTipOperCabCTeEnabled = isSelected;
				self.codTipNegCabCTeEnabled = isSelected;
				self.codServCabCTeEnabled = isSelected;
				self.comboBuscaPedFreteEnabled = isSelected;
				
				self.comboCodCenCusCabCTeEnabled = isSelected;
				self.comboCodNatCabCTeEnabled = isSelected;
				self.comboCodProjCabCTeEnabled = isSelected;
				
				self.copiaRateioPedFreteEnabled = isSelected;
				self.copiaCompradorPedFreteEnabled = isSelected;
				self.copiaCotacaoPedFreteEnabled = isSelected;
				self.copiaObsPedFreteEnabled = isSelected;
				self.copiaObsItemPedFreteEnabled = isSelected;
				
				self._formTipOprequired = !(self.importaCabCTe && self.comboTipoImportacaoCabCte == "C");
			}

            function setEnableExigePedFrete(){
				let isTipoImportacaoCentral = self.comboTipoImportacaoCabCte == "C";

				if(self.comboExigeVinculoNota == "N"){
					if (!isTipoImportacaoCentral) {
						self.exigePedFrete = false;
						self.exigePedFreteEnabled = false;
					} else {
						self.exigePedFreteEnabled = true;
						self.vinculaNotaNaoEletronicaEnabled = true;
					}
					self.vinculaNotaNaoEletronicaEnabled = false;
				}else{
					self.exigePedFreteEnabled = true;
					self.vinculaNotaNaoEletronicaEnabled = true;
				}
				
				self._formTipOprequired = !(self.importaCabCTe && self.comboTipoImportacaoCabCte == "C");
			}

            function saveConfig(){

                if(angular.isUndefined(_config)){
                    _config = {};
                }

                if(validarCampos() && _config != null) {
                    self.tolerancia = StringUtils.isEmpty(self.tolerancia) ? "0.00" : self.tolerancia;

                    let configProps = [
						"codTipOpCte",
						"codTipOpCteOS",
						"codBancoCte",
						"codNatCte",
						"codTipTitCte",
						"codCenterResultCte",
						"codBankAccountCte",
						"codProjectCte",
						"tipoDataCte",
						"obtencaoCFOP",
						"importaCabCTe",
						"tipoImportacaoCabCte",
						"codTipOperCabCTe",
						"codTipOperCabCTeInter",
						"codTipNegCabCTe",
						"codServCabCTe",
						"tipoBuscaPedFrete",
						"codCenCusCabCTe",
						"codNatCabCTe",
						"codProjCabCTe",
						"copiaRateioPedFrete",
						"copiaCompradorPedFrete",
						"copiaCotacaoPedFrete",
						"copiaObsPedFrete",
						"copiaObsItemPedFrete",
						"vincularCTeComplOrigem",
                        "aceitaEntradaCTeComNFeNaoEncontrada",
						"exigeVinculoNota",
						"exigePedFrete",
						"exigeCteComplementado",
						"vinculaNotaNaoEletronica",
						"criterioRateio",
						"tolerancia",
						"movPrioriVinChaveDuplic",
						"codEmpFatura",
						"codTipOperFatura",
						"codBcoFatura",
						"codCtaBcoIntFatura",
						"codTipTitFatura",
						"codNatFatura",
						"codCenCusFatura",
						"vlrToleranciaDiffFreteCalc",
					];

                    let objectProps = [
						"codTipOp",
						"codTipOpCteOS",
						"codBanco",
						"codNat",
						"codTipTit",
						"codCenterResult",
						"codBankAccount",
						"codProject",
						"comboDatas",
						"comboObtencaoCFOP",
						"importaCabCTe",
						"comboTipoImportacaoCabCte",
						"codTipOperCabCTe",
						"codTipOperCabCTeInter",
						"codTipNegCabCTe",
						"codServCabCTe",
						"comboBuscaPedFrete",
						"comboCodCenCusCabCTe",
						"comboCodNatCabCTe",
						"comboCodProjCabCTe",
						"copiaRateioPedFrete",
						"copiaCompradorPedFrete",
						"copiaCotacaoPedFrete",
						"copiaObsPedFrete",
						"copiaObsItemPedFrete",
						"vincularCTeComplOrigem",
                        "aceitaEntradaCTeComNFeNaoEncontrada",
						"comboExigeVinculoNota",
						"exigePedFrete",
						"exigeCteComplementado",
						"vinculaNotaNaoEletronica",
						"comboCriterioRateio",
						"tolerancia",
						"comboMovPrioriVinChaveDuplic",
						"codEmpFatura",
						"codTipOperFatura",
						"codBcoFatura",
						"codCtaBcoIntFatura",
						"codTipTitFatura",
						"codNatFatura",
						"codCenCusFatura",
						"vlrToleranciaDiffFreteCalc",
					];

                    for(let i = 0; i < configProps.length; i++) {
						if(!angular.isObject(_config[configProps[i]])) {
							_config[configProps[i]] = {};
						}

						if(StringUtils.emptyAsNull(self[objectProps[i]]) != null) {
							_config[configProps[i]].$ = self[objectProps[i]];
						}
					}

					$popupInstance.success(_config);
                }
            }

            function validarCampos(){
				if(((self._formTipOprequired) && StringUtils.isEmpty(self.codTipOp)) || StringUtils.isEmpty(self.codBanco)
					|| StringUtils.isEmpty(self.codNat) || StringUtils.isEmpty(self.codTipTit)){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('Comercial.ImportacaoXMLNotas.camposPreenchimentoObrigatorio'));
					return false;
				}

				if (self.importaCabCTe && (StringUtils.isEmpty(self.codTipOperCabCTe) || StringUtils.isEmpty(self.codTipNegCabCTe) || StringUtils.isEmpty(self.codServCabCTe))){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.lblTopCabecalhoCteEstObrigatorio'));
					return false;	
				}
				
				if(!isNaN(self.tolerancia) && (self.tolerancia < 0 || self.tolerancia > 100)){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('Comercial.ImportacaoXMLNotas.valorEntreZeroCem'));
					return false;
				}

				if(isNaN(self.codEmpFatura) || self.codEmpFatura <= 0){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.lblEmpresaObrigatoria'));
					return false;
				}

				if(isNaN(self.codBcoFatura) || self.codBcoFatura <= 0){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.codBcoFaturaObrigatorio'));
					return false;
				}

				if(isNaN(self.codTipOperFatura) || self.codTipOperFatura <= 0){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.codTipOperFaturaObrigatorio'));
					return false;
				}

				if(isNaN(self.codCtaBcoIntFatura) || self.codCtaBcoIntFatura <= 0){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.lblContaBancariaObrigatoria'));
					return false;
				}

				if(isNaN(self.codTipTitFatura) || self.codTipTitFatura <= 0){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.lblTipoDeTituloObrigatorio'));
					return false;
				}

				if(isNaN(self.codNatFatura) || self.codNatFatura <= 0){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.lblNaturezaObrigatoria'));
					return false;
				}

				if(isNaN(self.codCenCusFatura) || self.codCenCusFatura <= 0){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, i18n('definicoes.EntradaCTe.lblCentroDeResultadoObrigatorio'));
					return false;
				}
				
				return true;
			}

            function getCriteriaTipoOp() {
				let expression = "this.CODTIPOPER  <> 0  AND this.TIPMOV = '" + FINANCEIRO + "'"
					+ " AND this.CODMODDOC IN("+ CONHECIMENTO_TRANS_ROD_ELETRONICO + ","
					+ CONHECIMENTO_TRANS_ROD_CARGAS + ")";
				
				return Criteria(expression);
			}

            function getCriteriaTipoOpCteOS() {
				let expression = "this.CODTIPOPER  <> 0  AND this.TIPMOV = '" + FINANCEIRO + "'"
					+ " AND this.CODMODDOC = "+ CONHECIMENTO_TRANS_ROD_ELETRONICO_OS;
				
				return Criteria(expression);
			}

			function getCriteriaTipoOperacaoFatura(){
				return Criteria("this.CODTIPOPER  <> 0  AND this.TIPMOV = '" + FINANCEIRO + "'");
			}
        }
        
    ]);
