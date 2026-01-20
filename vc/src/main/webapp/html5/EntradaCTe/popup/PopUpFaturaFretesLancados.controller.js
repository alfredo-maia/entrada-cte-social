angular
    .module('EntradaCTeApp')
    .controller('PopUpFaturaFretesLancadosController', ['$scope', 'data', '$popupInstance', '$timeout', 'MessageUtils', 'DateUtils', 'ServiceProxy', 'SanPopup', 'EntradaCTeAppUtils', 'SanPopupStack', 
        function ($scope, data, $popupInstance, $timeout, MessageUtils, DateUtils, ServiceProxy, SanPopup, EntradaCTeAppUtils, SanPopupStack) {
            
            var self = this;

            var _paramsLerChaveCTe = data.paramsLerChaveCTe;
            var _onFinishOk = data.onFinishOk;
            var _codParcForn = _paramsLerChaveCTe.codParcForn;
            var _nuArquivosImp = _paramsLerChaveCTe.nuArquivos;
            var _vlrTotCTe = _paramsLerChaveCTe.vlrTotCTe;
            var _vlrTotTabCTeLanc = _paramsLerChaveCTe.vlrTotTabCTeLanc;
            var _jaProcessouUmaVez = false;

            self.dtEmissao;
            self.dtVencimento;
            self.nroFatura;
            self.pesqBanco;
            self.diferencaCobradaMaior = _paramsLerChaveCTe.difAmaior;
            self.valorFatura;
            self.desconto = 0;
            self.codigoBarras;
            self.linhaDigitavel;
            self.vlrTotalCteLancado = _vlrTotCTe;
            self.vlrTotalTabelaCteLancado = _vlrTotTabCTeLanc;
            self.obsFat = '';

            self.prazoPgtoTransp = _paramsLerChaveCTe.prazoPgtoForn;
            self.maxDtVenc = _paramsLerChaveCTe.maxDtVenc;
            self.minDtVenc = _paramsLerChaveCTe.minDtVenc;

            var _vlrLimiteFatura = (_vlrTotCTe - self.diferencaCobradaMaior);

            $scope.$success = finishPopUp;
            $scope.$dismiss = cancelar;

            function validaCamposObrigatorios(){
                
                if(angular.isUndefined(self.dtEmissao)){
                    MessageUtils.showAlert('Preencha o campo Data de Emissão');
                    return false;
                }

                if(angular.isUndefined(self.dtVencimento)){
                    MessageUtils.showAlert('Preencha o campo Data de Vencimento');
                    return false;
                }

                if(angular.isUndefined(self.nroFatura)){
                    MessageUtils.showAlert('Preencha o campo Número da Fatura');
                    return false;
                }

                if(angular.isUndefined(self.pesqBanco) || (!isNaN(Number(self.pesqBanco)) && Number(self.pesqBanco) == 0)){
                    MessageUtils.showAlert('Preencha o campo Banco');
                    return false;
                }

                if(angular.isUndefined(self.valorFatura) || self.valorFatura <= 0 || isNaN(self.valorFatura)){
                    MessageUtils.showAlert('Preencha o campo Valor da Fatura');
                    return false;
                }

                /*if(angular.isUndefined(self.codigoBarras)){
                    MessageUtils.showAlert('Preencha o campo Código de Barras');
                    return false;
                }

                if(angular.isUndefined(self.linhaDigitavel)){
                    MessageUtils.showAlert('Preencha o campo Linha Digitável');
                    return false;
                }*/

                return true;
            }

            function removerFatura(records, onResult){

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
            

            function finishPopUp(){

                if(_jaProcessouUmaVez){
                    executeRollbackArquivos(
                        function(){
                            finalizarCTe();
                        }
                    );
                } else {
                    finalizarCTe();
                }
            }

            function finalizarCTe(){

                /*testeOpenPopUpProcessamentoXML();
                return;*/

                if(! validaCamposObrigatorios()){
                    return;
                }

                MessageUtils.simpleConfirm('Deseja realmente finalizar ?')
                .then(function(sim){ 

                    var param ={
                        dtEmissao: DateUtils.formatDate(self.dtEmissao),
                        dtVencimento: DateUtils.formatDate(self.dtVencimento),
                        minDtVenc: self.minDtVenc,
                        nroFatura: self.nroFatura,
                        codBco: self.pesqBanco,
                        difCobMaior: self.diferencaCobradaMaior,
                        vlrFatura: self.valorFatura,
                        desconto: self.desconto,
                        codTranspPri: _codParcForn,
                        codBarras: self.codigoBarras,
                        linhaDigitavel: self.linhaDigitavel,
                        vlrLimiteFatura: _vlrLimiteFatura,
                        nuArquivos: _nuArquivosImp,
                        vlrTotalCteLancado: self.vlrTotalCteLancado,
                        obsFat: self.obsFat
                    }
                    
                    ServiceProxy.callService('entrada_cte@EntradasCTeSP.finalizarLeituraChaveCTe', {
                        params: param
                    }).then(function(response){
                        _jaProcessouUmaVez = true;
                        $timeout(function(){
                            openPopUpProcessamentoXML();
                        }, 500, false)
                        
                    }, function(error){

                    });
                },function(nao){
                            
                });
            }

            function cancelar(){

                if(_jaProcessouUmaVez){
                    executeRollbackArquivos(
                        function(){
                            removeFatura();
                        }
                    );
                } else {
                    removeFatura();
                }
            }

            function removeFatura(){
                var param ={
                    nuArquivos: _nuArquivosImp
                }

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.removerFatura', {
                    params: param
                }).then(function(response){
                    $popupInstance.dismiss();
                }, function(error){
                    $popupInstance.dismiss();
                });
            }

            function testeOpenPopUpProcessamentoXML(){

                SanPopup.open({
                    title: 'Aguarde',
                    templateUrl: 'html5/EntradaCTe/popup/PopUpProcessamentoXML.tpl.html',
                    controller: 'PopUpProcessamentoXMLController',
                    controllerAs: 'ctrl',
                    showBtnOk: false,
                    showBtnCancel: false,
                    hideHeader: true,
                    size: 'alert',
                    resolve: {
                        data: {
                            teste: true,
                            nuArquivos: _nuArquivosImp,
                            onSuccess: function(obj){
                                MessageUtils.showInfo(obj.responseMsg).then(function(){
                                    _onFinishOk();
                                    obj.popup.success();
                                    $popupInstance.success();
                                });
                            },
                            onError: function(obj){
                                executeRollbackArquivos();
                                obj.popup.success();
                                $popupInstance.success();
                            },
                        }
                    }
                }).result;
            }

            function openPopUpProcessamentoXML(){

                SanPopup.open({
                    title: 'Aguarde',
                    templateUrl: 'html5/EntradaCTe/popup/PopUpProcessamentoXML.tpl.html',
                    controller: 'PopUpProcessamentoXMLController',
                    controllerAs: 'ctrl',
                    showBtnOk: false,
                    showBtnCancel: false,
                    hideHeader: true,
                    keyboard: false,
                    size: 'alert',
                    resolve: {
                        data: {
                            nuArquivos: _nuArquivosImp,
                            onSuccess: function(obj){
                                MessageUtils.showInfo(obj.responseMsg).then(function(){
                                    _onFinishOk();
                                    obj.popup.success();
                                    $popupInstance.success();
                                });
                            },
                            onError: function(obj){
                                executeRollbackArquivos();
                                _onFinishOk();
                                obj.popup.success();
                                $popupInstance.success();
                            },
                        }
                    }
                }).result;
            }

            function executeRollbackArquivos(onCallBack){

                var param ={
                    nuArquivos: _nuArquivosImp
                }

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.executeRollbackCTesProcessados', {
                    params: param
                }).then(function(response){
                    
                    if(onCallBack){
                        onCallBack();
                    }

                });
                
            }
            
        }
        
    ]);
