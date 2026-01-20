angular
    .module('EntradaCTeApp')
    .controller('PopUpOcorrenciasTransporteController', ['$scope', 'data', '$popupInstance', 'ServiceProxy', 'DateUtils', 'StringUtils', 'MessageUtils', 'DateUtils', 'i18n',  
        function ($scope, data, $popupInstance, ServiceProxy, DateUtils, StringUtils, MessageUtils, DateUtils, i18n) {
            
            var self = this;

            var _recebidos = data.recebidos;
            var _onCreateOcorrencia = data.onCreateOcorrencia;

            self.dataOcorrencia;
            self.descricaoOcorrencia;
            self.nomeAtendente;

            $scope.$success = finishAndCloseME;
            $scope.$dismiss = closeME;

            function podeFinalizar(){

                if(StringUtils.isEmpty(self.dataOcorrencia)){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, 'Preencha o campo ' + i18n('definicoes.EntradaCTe.dataOcorrencia'));
					return false;
				}

                if(temDiffDates()){
                    return false;
                }

                if(StringUtils.isEmpty(self.descricaoOcorrencia)){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, 'Preencha o campo ' + i18n('definicoes.EntradaCTe.descricaoOcorrencia'));
					return false;
				}

                if(StringUtils.isEmpty(self.nomeAtendente)){
					MessageUtils.showAlert(MessageUtils.TITLE_WARNING, 'Preencha o campo ' + i18n('definicoes.EntradaCTe.nomeAtendente'));
					return false;
				}

                return true;
            }

            function temDiffDates() {

                var dtNow = DateUtils.getToday();

                if (typeof self.dataOcorrencia === 'string' || typeof self.dataOcorrencia === String) {
                    self.dataOcorrencia = DateUtils.buildDate(self.dataOcorrencia);
                }

                if(DateUtils.compare(self.dataOcorrencia, dtNow) < 0){
                    var diff = DateUtils.diffDates(self.dataOcorrencia, dtNow);

                    if(diff > 120){
                        MessageUtils.showAlert(MessageUtils.TITLE_WARNING, 'Data da Ocorrência não pode ser menor que ' + DateUtils.dateToString(DateUtils.subtract(dtNow, 120)));
                        return true;
                    }
                    
                } else if(DateUtils.compare(self.dataOcorrencia, dtNow) > 0){
                    MessageUtils.showAlert(MessageUtils.TITLE_WARNING, 'Data da Ocorrência não pode ser maior que hoje');
                    return true;
                }

                return false;
            }

            function finishAndCloseME(){

                if(!podeFinalizar()){
                    return;
                }
                
                var param = {
                    "dataOcorrencia": DateUtils.formatDate(self.dataOcorrencia),
                    "descricaoOcorrencia": self.descricaoOcorrencia,
                    "nomeAtendente": self.nomeAtendente,
                    "recebidos": _recebidos
                };

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.ocorrenciasDeTransporte', {
                    params: param
                }).then(function(response){
                    _onCreateOcorrencia($popupInstance);
                });
            }

            function closeME(){
                $popupInstance.dismiss();
            }
        }
        
    ]);
