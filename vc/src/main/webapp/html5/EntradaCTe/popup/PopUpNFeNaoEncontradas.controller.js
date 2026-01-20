angular
    .module('EntradaCTeApp')
    .controller('PopUpNFeNaoEncontradasController', ['$scope', 'data', '$popupInstance', 'SkApplicationInstance', 'StringUtils', 'EntradaCTeAppUtils', 'ObjectUtils', 
        function ($scope, data, $popupInstance, SkApplicationInstance, StringUtils, EntradaCTeAppUtils, ObjectUtils) {
            
            var self = this;
            var _callBackSuccess = data.doFinish;
            var _calBackCancel = data.doCancelar;

            var _recordsDS;

            var _nfes = data.nfes;
            var _nroCTe = EntradaCTeAppUtils.getObjectValue(_nfes.NROCTE);
            var _chaveCTe = EntradaCTeAppUtils.getObjectValue(_nfes.CHAVECTE);
            var _cnpjEmissor = EntradaCTeAppUtils.getObjectValue(_nfes.CNPJEMISS);

            ObjectUtils.implements(self, IDatagridInterceptor);

            self.resourceID= SkApplicationInstance.getResourceID();
            self.gridConfigNFNotExists = self.resourceID + '.gridConfigNFNotExists';

            self.msg = StringUtils.substitute('A(s) Chave(s) NFe abaixo, vinculadas ao CTe ({0}), não foi encontrada no sistema ou não está autorizada!', _nroCTe);
            self.dsChavesAcesso;

            //Functions IDatagridInterceptor
            self.interceptColumnMetadata = interceptColumnMetadata;

            self.onDatasetCreated = onDatasetCreated;
            self.refreshHandler = refreshHandler;

            self.onDatagridLoaded = onDatagridLoaded;

            $scope.$success = finishPopUp;
            $scope.$dismiss = cancelar;
        
            init();

            function init(){
                self.inputValue = "C";
            }

            function interceptColumnMetadata(fieldMd){

                if(angular.isDefined(fieldMd) && (fieldMd.name === 'CHAVENFE' || fieldMd.name === 'RAZAOSOCIAL')){
                    fieldMd.width = 300;
                }

                return fieldMd;
            }

            function onDatasetCreated(dataset){
                self.dsChavesAcesso = dataset;
                self.dsChavesAcesso.init().then(function(){
                    addRecords();
                });
            }

            function refreshHandler(request){
                return _recordsDS;
            }

            function onDatagridLoaded(datagrid){
                self.gridChaveAcesso = datagrid;
            }

            function addRecords(){
                var registros = data.nfes.entities.entity;

                if(angular.isArray(registros)){

                    var records = [];

                    for(var i = 0; i < registros.length; i++){

                        var registro = registros[i];

                        var record = new Object();

                        for(var item in registro){
                            record[item] = EntradaCTeAppUtils.getObjectValue(registro[item]);
                        }

                        records.push(record);
                    }

                    self.dsChavesAcesso.addRecordsAsObjects(records);

                } else {
                    var record = new Object();

                    for(var item in registros){
                        record[item] = EntradaCTeAppUtils.getObjectValue(registros[item]);
                    }

                    self.dsChavesAcesso.addRecordsAsObjects(record)
                }
            }

            function finishPopUp(){
                _callBackSuccess(
                    {
                        popup: $popupInstance, 
                        opcaoEscolhida: self.inputValue, 
                        cte: {
                            nroCTe: _nroCTe,
                            chaveCTe: _chaveCTe,
                            cnpjEmissor: _cnpjEmissor,
                            registros: [],
                        } 
                    }
                );
            }

            function cancelar(){
                _calBackCancel($popupInstance);
            }
        }
        
    ]);