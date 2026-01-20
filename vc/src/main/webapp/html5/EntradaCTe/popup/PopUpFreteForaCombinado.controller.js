angular
    .module('EntradaCTeApp')
    .controller('PopUpFreteForaCombinadoController', ['$scope', 'data', '$popupInstance', 'SkApplicationInstance', 'EntradaCTeAppUtils', 'ObjectUtils', 
        function ($scope, data, $popupInstance, SkApplicationInstance, EntradaCTeAppUtils, ObjectUtils) {
            
            var self = this;
            var _callBackSuccess = data.doFinish;
            var _calBackCancel = data.doCancelar;

            var _recordsDS;

            self.resourceID= SkApplicationInstance.getResourceID();

            self.dsFretes;

            self.onDatasetCreated = onDatasetCreated;
            self.refreshHandler = refreshHandler;

            $scope.$success = finishPopUp;
            $scope.$dismiss = cancelar;

            init();

            function init(){
                self.msg = 'O valor do frete cobrado está maior que o valor correto!';
                self.inputValue = "D";
            }

            function interceptColumnMetadata(fieldMd){

                if(angular.isDefined(fieldMd) && (fieldMd.name === 'CHAVECTE' || fieldMd.name === 'CHAVENFE')){
                    fieldMd.width = 300;
                }

                return fieldMd;
            }

            function onDatasetCreated(dataset){
                self.dsFretes = dataset;
                self.dsFretes.init().then(function(){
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
                var registros = data.fretes.entities.entity;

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

                    self.dsFretes.addRecordsAsObjects(records);

                } else {
                    var record = new Object();

                    for(var item in registros){
                        record[item] = EntradaCTeAppUtils.getObjectValue(registros[item]);
                    }

                    self.dsFretes.addRecordsAsObjects(record);
                }

                self.dsFretes.gotoRow(0);
            }

            function finishPopUp(){
                _callBackSuccess({popup: $popupInstance, opcaoEscolhida: self.inputValue});
            }

            function cancelar(){
                _calBackCancel($popupInstance);
            }
        }
        
    ]);