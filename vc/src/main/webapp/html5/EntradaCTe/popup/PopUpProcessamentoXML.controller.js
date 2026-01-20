angular
    .module('EntradaCTeApp')
    .controller('PopUpProcessamentoXMLController', ['$scope', 'data', '$popupInstance', '$timeout', 'ServiceProxy', 'MessageUtils', 'StringUtils', 'EntradaCTeAppUtils',
        function ($scope, data, $popupInstance, $timeout, ServiceProxy, MessageUtils, StringUtils, EntradaCTeAppUtils) {
            
            var self = this;
            var _nuArquivosImp = data.nuArquivos;
            var _onSuccess = data.onSuccess;
            var _onError = data.onError;

            init();

            function init(){

                if(angular.isUndefined(data.teste)){
                    $timeout(function(){
                        processarCTes();
                    }, 500, false)
                }
            }

            function processarCTes(){

                var param ={
                    nuArquivos: _nuArquivosImp,
                    reprocessar: true,
                    multiplosAvisos: _nuArquivosImp.length > 1
                }

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.processarCTes', {
                    params: param
                }).then(function(response){

                    var retorno = response.responseBody.retorno;

                    var responseMsg = EntradaCTeAppUtils.getObjectValue(retorno['RESPONSE']);

                    _onSuccess({popup: $popupInstance, responseMsg: responseMsg});
                }, function(error){
                    _onError({popup: $popupInstance, error: error})
                });
            }
        }
        
    ]);
