angular
    .module('EntradaCTeApp')
    .controller('PopUpLerChaveCTeController', ['$scope', 'data', '$popupInstance', '$timeout', 'i18n', 'MessageUtils', 'ServiceProxy', 'SkConstants', 'StringUtils', 'ArrayUtils', 'ObjectUtils', 'EntradaCTeAppUtils', 'SanPopup', 
        function ($scope, data, $popupInstance, $timeout, i18n, MessageUtils, ServiceProxy, SkConstants, StringUtils, ArrayUtils, ObjectUtils, EntradaCTeAppUtils, SanPopup) {
            
            var self = this;

            var _finishHandler = data.finishHandler;
            var _closeHandler = data.closeHandler;
            var _tipo = data.tipoReg;

            var _recordsDS;

            ObjectUtils.implements(self, IDatagridInterceptor);

            self.dsChaveAcesso;
            self.txtChaveAcesso;
            self.gridChaveAcesso;

            self.refreshHandler = refreshHandler;
            self.keyDownEvents = keyDownEvents;
            self.setFocusOnChaveAcesso = setFocusOnChaveAcesso;
            self.removerSelecionados = removerSelecionados;

            //Functions IDatagridInterceptor
            self.interceptColumnMetadata = interceptColumnMetadata;

            self.onDatasetCreated = onDatasetCreated;
            self.onDatagridLoaded = onDatagridLoaded;

            $scope.$success = finishAndCloseME;
            $scope.$dismiss = closeME;

            init();

            function init(){

                ServiceProxy.addSingleClientEvent("me.handz.caller.popup.nfe.nao.encontrada", function(clientEvent, recaller){

                    var nfeElem = clientEvent.NFeNaoEncontrada;

                    var objNFes = nfeElem.entities.entity;

                    if(! angular.isArray(objNFes)){
                        objNFes = [objNFes];
                    }

                    openPopUpNFeNaoEncontrada(nfeElem, function(obj){

                        if(angular.isDefined(obj) && obj.opcaoEscolhida == 'C'){

                            var registros = objNFes;
                            obj.cte.registros = registros;

                            var params = recaller.params;

                            params.params.retNFes = true;
                            params.params.objNfes = obj;
                            params.params.optNFesNaoEncontrada = obj.opcaoEscolhida;
                            recaller.reCall(params);
                        } else {
                            self.txtChaveAcesso = '';
                            setFocusOnChaveAcesso();
                        }
                    });
                   
                });

                ServiceProxy.addSingleClientEvent("me.handz.caller.popup.frete.fora.combinado", function(clientEvent, recaller){

                    var fretes = clientEvent.recallerElem;

                    var objFrete = fretes.entities.entity;

                    if(! angular.isArray(objFrete)){
                        objFrete = [objFrete];
                    }

                    openPopUpFreteForaCombinado(fretes, function(optionValue){

                        if(optionValue == 'C'){
                            var params = recaller.params;
                            params.params.retFreteCombinado = true;
                            params.params.optFreteCombinado = optionValue;
                            params.params.objFrete = objFrete;
                            recaller.reCall(params);
                        } else {
                            self.txtChaveAcesso = '';
                            setFocusOnChaveAcesso();
                        }
                    });
                   
                });

                setTimeout(function(){
                    setFocusOnChaveAcesso();
                }, 1000, false);
            }

            function openPopUpNFeNaoEncontrada(nfeElem, callBack){

                SanPopup.open({
                    title: 'Atenção',
                    templateUrl: 'html5/EntradaCTe/popup/PopUpNFeNaoEncontradas.tpl.html',
                    controller: 'PopUpNFeNaoEncontradasController',
                    controllerAs: 'ctrl',
                    showBtnOk: true,
                    showBtnCancel: true,
                    okBtnLabel: 'Continuar',
                    cancelBtnLabel: i18n("Geral.lblCancelar"),
                    size: 'lg',
                    resolve: {
                        data: {
                            nfes: nfeElem,
                            doFinish: function(obj){

                                if(angular.isDefined(callBack)){
                                    callBack(obj);
                                }
                                
                                obj.popup.success();
                            },
                            doCancelar: function(popup){

                                if(angular.isDefined(callBack)){
                                    callBack("D");
                                }

                                popup.success();
                            }
                        }
                    }
                }).result;
            }

            function openPopUpFreteForaCombinado(fretes, callBack){

                SanPopup.open({
                    title: 'Atenção',
                    templateUrl: 'html5/EntradaCTe/popup/PopUpFreteForaCombinado.tpl.html',
                    controller: 'PopUpFreteForaCombinadoController',
                    controllerAs: 'ctrl',
                    showBtnOk: true,
                    showBtnCancel: true,
                    okBtnLabel: 'Continuar',
                    cancelBtnLabel: i18n("Geral.lblCancelar"),
                    size: 'lg',
                    resolve: {
                        data: {
                            fretes: fretes,
                            doFinish: function(obj){
                                callBack(obj.opcaoEscolhida);
                                obj.popup.success();
                            },
                            doCancelar: function(popup){
                                callBack("X");
                                popup.success();
                            }
                        }
                    }
                }).result;
            }

            function existeChaveInGrid(chaveAcesso){
                var existRegistro = false;

                self.dsChaveAcesso.getRecordsAsObject().forEach(function(item){

                    if(item['CHAVEACESSO'] == chaveAcesso){
                        existRegistro = true;

                        return;
                    }
                });

                return existRegistro;
            }

            function lerChaveAcesso(){

                if(StringUtils.isEmpty(self.txtChaveAcesso)){

                    closeME();

                    return;
                }

                if(self.txtChaveAcesso.length != 44){

                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgQuantidadeDigitosDeveSer44')).then(function(){
    
                        setFocusOnChaveAcesso();
                    });

                    return;
                }

                if(existeChaveInGrid(self.txtChaveAcesso)){
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgChaveAcessoJaExiste')).then(function(){
    
                        setFocusOnChaveAcesso();
                    });

                    return;
                }

                var codForn = 0; 

                if(self.dsChaveAcesso.size() > 0){
                    codForn = self.dsChaveAcesso.getRecordsAsObject()[0]['CODPARC'];
                }
                
                var param = {
                    "chaveAcesso": self.txtChaveAcesso,
                    codForn: codForn
                };

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.lerChaveCTe', {
                    params: param
                }).then(function(response){

                    if(! angular.isUndefined(ObjectUtils.getEmptyAsUndefined(response.responseBody))){

                        var registro = response.responseBody.entities.entity;

                        var record = new Object();

                        for(var item in registro){
                            record[item] = EntradaCTeAppUtils.getObjectValue(registro[item]);
                        }

                        if(existeChaveInGrid(record['CHAVEACESSO'])){
                            MessageUtils.showError(i18n('definicoes.EntradaCTe.msgChaveAcessoJaExiste')).then(function(){
            
                                setFocusOnChaveAcesso();
                            });
        
                            return;
                        }

                        self.dsChaveAcesso.addRecordsAsObjects(record);

                        self.txtChaveAcesso = '';
                        setFocusOnChaveAcesso();
                    }

                }, function(error){
                    setFocusOnChaveAcesso();
                });
            }

            function refreshHandler(request){
                return _recordsDS;
            }

            function keyDownEvents(event){

                switch(event.keyCode){
                    case SkConstants.KEY_CODE.ENTER:

                        if(StringUtils.isEmpty(self.txtChaveAcesso)){
                            finishAndCloseME();
                        } else {
                            lerChaveAcesso();
                        }
                        
                        break;
                    default:
                        break;
                }
            }

            function setFocusOnChaveAcesso(){
                var chaveInput = document.getElementById('chaveInput');
                
                if(chaveInput){
                    setTimeout(function(){
                        chaveInput.firstChild.focus();
                        chaveInput.firstChild.click();
                    }, 500)
                }
            }

            function removerSelecionados(){
                if(self.dsChaveAcesso.isEmpty()){
                    MessageUtils.showError(MessageUtils.TITLE_ERROR, i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'));
                    return;
                }

                var recordsSelected = self.dsChaveAcesso.getSelectedRecordsAsObjects();

                if(recordsSelected.length == 0 ){
                    MessageUtils.showError(MessageUtils.TITLE_ERROR, i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'));
                    return;
                }

                //TODO: Criar chamada para desfazer Cte lido
                desfazerCTeLido(recordsSelected, function(error){

                    if(error == null){
                        recordsSelected.forEach(function(data){
                            var index = ArrayUtils.indexOf(self.dsChaveAcesso.getRecordsAsObject(), data, true);
                            ArrayUtils.removeAtIndex(self.dsChaveAcesso.getRecords(), index);
                        });
    
                        var records = self.dsChaveAcesso.getRecordsAsObject();
        
                        self.dsChaveAcesso.clearDataSet();
    
                        if(! angular.isUndefined(records) && records != null){
                            self.dsChaveAcesso.addRecordsAsObjects(records);
                        }
                    }
                });
            }

            function desfazerCTeLido(records, onResult){

                if(records.length == 0 ){
                    onResult(null);
                    return;
                }

                var chavesAcesso = "";

                records.forEach(function(item){

                    if(chavesAcesso.length > 0){
                        chavesAcesso += ",";
                    }

                    chavesAcesso += item["CHAVEACESSO"];
                });

                var param = {
                    "chavesAcesso": chavesAcesso
                };

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.desfazerCteLido', {
                    params: param
                }).then(function(response){
                    onResult(null);
                }, function(error){
                    onResult(error);
                });
            }

            function interceptColumnMetadata(fieldMd){

                if(angular.isDefined(fieldMd) && fieldMd.name === 'CHAVEACESSO'){
                    fieldMd.width = 400;
                }

                return fieldMd;
            }

            function onDatasetCreated(dataset){
                self.dsChaveAcesso = dataset;
                self.dsChaveAcesso.initAndRefresh();
            }

            function onDatagridLoaded(datagrid){
                self.gridChaveAcesso = datagrid;
            }

            function finishAndCloseME(){

                if(self.dsChaveAcesso.isEmpty() && self.dsChaveAcesso.size() == 0){

                    $timeout(function(){
                        executeClosePopUp();
                    }, 0, false)
                    
                    return;
                }

                var itens = self.dsChaveAcesso.getRecordsAsObjects();

                var arquivos = "";
                var codParcForn = 0;
                var difAmaior = 0;
                var vlrTotCTe = 0;
                var vlrTotTabCTeLanc = 0;
                var maxDtVenc = "";
                var minDtVenc = "";
                var prazoPgtoForn = "";

                var currentDhEmiss = null;

                itens.forEach(function(item){

                    if(arquivos.length > 0){
                        arquivos += ", ";
                    }

                    codParcForn = item["CODPARC"];

                    arquivos += item["NUARQUIVO"];

                    difAmaior += Number(item["VLRFRETEAMAIOR"]);

                    vlrTotCTe += Number(item["VLRCTE"]);

                    vlrTotTabCTeLanc += Number(item["VLRTOTTABCTELANC"]);

                    prazoPgtoForn = item["PRAZOPGTOFORN"];

                    var dhEmiss = item["DHEMISS"];

                    var dtMinVencFatCTe = item["DTMINVENCFATCTE"];

                    if(currentDhEmiss != null){

                        if(dhEmiss > currentDhEmiss){
                            currentDhEmiss = dhEmiss;
                            minDtVenc = dtMinVencFatCTe;
                        }
                    } else {
                        currentDhEmiss = dhEmiss;
                        minDtVenc = dtMinVencFatCTe;
                    }
                    
                    maxDtVenc = currentDhEmiss;
                });

                var param = {
                    "codParcForn": codParcForn,
                    "nuArquivos": arquivos,
                    "difAmaior": difAmaior,
                    "vlrTotCTe" : vlrTotCTe,
                    "vlrTotTabCTeLanc" : vlrTotTabCTeLanc,
                    "prazoPgtoForn": prazoPgtoForn,
                    "maxDtVenc": maxDtVenc,
                    "minDtVenc": minDtVenc
                };

                SanPopup.open({
                    title: 'Fatura dos Fretes Lançados',
                    templateUrl: 'html5/EntradaCTe/popup/PopUpFaturaFretesLancados.tpl.html',
                    controller: 'PopUpFaturaFretesLancadosController',
                    controllerAs: 'ctrl',
                    showBtnOk: true,
                    showBtnCancel: true,
                    okBtnLabel: 'Finalizar',
                    cancelBtnLabel: i18n("Geral.lblCancelar"),
                    size: 'lg',
                    resolve: {
                        data: {
                            paramsLerChaveCTe: param,
                            onFinishOk: function(){
                                $popupInstance.dismiss();
                            }
                        }
                    }
                }).result;
            }

            function closeME(){

                var records = self.dsChaveAcesso.getRecordsAsObject();

                if(records && records.length > 0){
                    MessageUtils.simpleConfirm(i18n('definicoes.EntradaCTe.msgExisteRegistrosIncluidosLeituraCTe'))
                    .then(function(sim){ 
                        desfazerCTeLido(records, function(error){
                            if(error == null){
                                if(_closeHandler != null){
                                    _closeHandler();
                                }
                                
                                $popupInstance.dismiss();
                            }
                        });
                        
                    });
                } else {
                    $popupInstance.dismiss();
                }
            }

            function executeClosePopUp(){

                if(angular.isDefined(_finishHandler) && _finishHandler != null){
                    _finishHandler();
                }

                $popupInstance.success();
            }
        }
        
    ]);
