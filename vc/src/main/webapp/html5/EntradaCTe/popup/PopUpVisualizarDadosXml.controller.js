angular
    .module('EntradaCTeApp')
    .controller('PopUpVisualizarDadosXmlController', ['$scope', 'data', '$popupInstance', 'SkApplicationInstance', 'GridConfig', 'EntradaCTeAppUtils', 'ObjectUtils', 'ArrayUtils', 
        function ($scope, data, $popupInstance, SkApplicationInstance, GridConfig, EntradaCTeAppUtils, ObjectUtils, ArrayUtils) {
            
            var self = this;

            ObjectUtils.implements(self, IFormInterceptor);

            var _records = data.records;
            var _recordsCab = data.recordsCab;

            var _nuArquivo = data.nuArquivo;
            
            var _recordsFin = data.recordsFin;
            var _recordsDS;
            var _recordsFinDS;
            
            var _recordsInfoCarga;
            var _recordsValoresPorTipoFrete;

            var _fieldsInvisible = ["VLRPROPFRETENFE", "VLRCALC", "VLRLANCMANUAL", "VLRDIF","DHINC","CODUSUINC"];

            self.isClickXMLRecebido = data.isClickXMLRecebido;

            self.resourceID= SkApplicationInstance.getResourceID();
            self.gridConfigXmlView = self.resourceID + '.gridConfigXmlView';

            self.gridConfigInfoCarga = self.resourceID + '.gridConfigInfoCarga';
            self.gridConfigValTipoFrete = self.resourceID + '.gridConfigValTipoFrete';
            self.gridConfigNFVinculadas = self.resourceID + '.gridConfigNFVinculadas';
            self.gridConfigFatFreteLanc = self.resourceID + '.gridConfigFatFreteLanc';

            self.dsXmlView;
            self.dgXmlView;
            
            self.dsInfoCarga;
            self.dgInfoCarga;

            self.dsVPrest;
            self.dgVPrest;

            self.dsNFVinculadas;
            self.dgNFVinculadas;
            self.dgFatFreteLanc;

            self.dsFinaceiro;
            self.dgFinaceiro;

            self.emit = new Object();
            self.dest = new Object();
            self.rem = new Object();
            self.geral = new Object();
            self.vPrest = new Object();
            self.impostos = new Object();
            self.obsElem = new Object();

            self.total = new Object();
            self.transp = new Object();

            //Create Datasets
            self.onDatasetCreatedInfoCarga = onDatasetCreatedInfoCarga;
            self.onDatasetCreatedValoresPorTipoFrete = onDatasetCreatedValoresPorTipoFrete;
            self.onDatasetCreatedNFVinculadas = onDatasetCreatedNFVinculadas;
            self.onDatasetCreatedFreteLanc = onDatasetCreatedFreteLanc;

            self.onDatasetCreatedFinanceiro = onDatasetCreatedFinanceiro;
            self.onDatagridFinCreate = onDatagridFinCreate;
            self.refreshHandlerFin = refreshHandlerFin;

            //Create Datagrids
            self.onDatagridInfoCarga = onDatagridInfoCarga;
            self.onDatagridValoresPorTipoFrete = onDatagridValoresPorTipoFrete;
            self.onDatagridNFVinculadas = onDatagridNFVinculadas;
            self.onDatagridFatFreteLanc = onDatagridFatFreteLanc;

            self.onDatasetCreated = onDatasetCreated;
            self.onDatagridCreate = onDatagridCreate;

            // InterceptMetadata
            self.interceptMetadataNFVinc = interceptMetadataNFVinc;

            //RefreshHandlers
            self.refreshHandlerInfoCarga = refreshHandlerInfoCarga;
            self.refreshHandlerValoresPorTipoFrete = refreshHandlerValoresPorTipoFrete;
            self.refreshHandler = refreshHandler;

            //IFormInterceptor
            self.interceptField = interceptField;

            init();

            function init(){

                GridConfig.registerGridConfig(self.gridConfigNFVinculadas, self.gridConfigNFVinculadas, undefined, true);

                buildEmit();
                buildDest();
                buildTomador();
                buildAbaGeral();
                buildAbaInfoCarga();
                buildAbaValoresPorTipoFrete();
                buildAbaValorTipoFrete();
                buildAbaImpostos();
                buildAbaObservacao();
            }
            
            function buildEmit(){
                for(var reg in _recordsCab.emit){

                    if(reg == "enderEmit"){

                        for(var ender in _recordsCab.emit[reg]){

                            if(angular.isUndefined(self.emit[reg])){
                                self.emit[reg] = new Object();
                            }

                            self.emit[reg][ender] = EntradaCTeAppUtils.getObjectValue(_recordsCab.emit[reg][ender]);
                        }

                    } else {
                        self.emit[reg] = EntradaCTeAppUtils.getObjectValue(_recordsCab.emit[reg]);
                    }
                }
            }

            function buildDest(){

                for(var reg in _recordsCab.dest){

                    if(reg == "enderDest"){

                        for(var ender in _recordsCab.dest[reg]){

                            if(angular.isUndefined(self.dest[reg])){
                                self.dest[reg] = new Object();
                            }

                            self.dest[reg][ender] = EntradaCTeAppUtils.getObjectValue(_recordsCab.dest[reg][ender]);
                        }

                    } else {
                        self.dest[reg] = EntradaCTeAppUtils.getObjectValue(_recordsCab.dest[reg]);
                    }
                }
            }

            function buildTomador(){

                for(var reg in _recordsCab.rem){

                    if(reg == "enderReme"){

                        for(var ender in _recordsCab.rem[reg]){

                            if(angular.isUndefined(self.rem[reg])){
                                self.rem[reg] = new Object();
                            }

                            self.rem[reg][ender] = EntradaCTeAppUtils.getObjectValue(_recordsCab.rem[reg][ender]);
                        }

                    } else {
                        self.rem[reg] = EntradaCTeAppUtils.getObjectValue(_recordsCab.rem[reg]);
                    }
                }
            }

            function buildAbaGeral(){
                for(var reg in _recordsCab.geral){
                    self.geral[reg] = EntradaCTeAppUtils.getObjectValue(_recordsCab.geral[reg]);
                }
            }

            function buildAbaInfoCarga(){
                _recordsInfoCarga = _recordsCab.infoCarga.entities.entity;
            }

            function buildAbaValoresPorTipoFrete(){
                _recordsValoresPorTipoFrete = _recordsCab.vPrest.entities.entity;
            }

            function buildAbaValorTipoFrete(){

                for(var reg in _recordsCab.vPrest){

                    if(reg == "Comp"){

                        for(var comp in _recordsCab.vPrest[reg]){

                            if(angular.isUndefined(self.vPrest[reg])){
                                self.vPrest[reg] = new Object();
                            }

                            self.vPrest[reg][comp] = EntradaCTeAppUtils.getObjectValue(_recordsCab.vPrest[reg][comp]);
                        }

                    } else {
                        self.vPrest[reg] = EntradaCTeAppUtils.getObjectValue(_recordsCab.vPrest[reg]);
                    }
                }
            }

            function buildAbaImpostos(){
                for(var reg in _recordsCab.impostos){

                    if(reg == "icms"){

                        for(var icms in _recordsCab.impostos[reg]){

                            if(angular.isUndefined(self.impostos[reg])){
                                self.impostos[reg] = new Object();
                            }

                            self.impostos[reg][icms] = EntradaCTeAppUtils.getObjectValue(_recordsCab.impostos[reg][icms]);
                        }

                    } else {
                        self.impostos[reg] = EntradaCTeAppUtils.getObjectValue(_recordsCab.impostos[reg]);
                    }
                }
            }

            function buildAbaObservacao(){
                self.obsElem['obs'] = EntradaCTeAppUtils.getObjectValue(_recordsCab.obsElem.obs);
            }

            function onDatasetCreated(dataset){
                self.dsXmlView = dataset;
                self.dsXmlView.init().then(function(){
                    self.dsXmlView.addRecordsAsObjects(_records);
                });
            }

            function onDatagridCreate(datagrid){
                self.dgXmlView = datagrid;
            }

            function interceptMetadataNFVinc(fields){
                var len = fields.length;
                var field;

                for(var i = 0; i < len; i ++){
                    field = fields[i];

                    if(! self.isClickXMLRecebido && ArrayUtils.isIn(_fieldsInvisible, field.name)){
                        field.visible = false;
                    }

                    field.readOnly = true;
                }
            }

            function refreshHandlerInfoCarga(request){
                return _recordsInfoCarga;
            }

            function refreshHandlerValoresPorTipoFrete(request){
                return _recordsValoresPorTipoFrete;
            }

            function refreshHandler(request){
                return _recordsDS;
            }

            function interceptField(field, dataset) {
                field.enabled = false;
            }

            function onDatasetCreatedInfoCarga(dataset){
                self.dsInfoCarga = dataset;
                self.dsInfoCarga.init().then(function(){
                    self.dsInfoCarga.addRecordsAsObjects(_recordsInfoCarga);
                });
            }

            function onDatasetCreatedValoresPorTipoFrete(dataset){
                self.dsVPrest = dataset;
                self.dsVPrest.init().then(function(){
                    self.dsVPrest.addRecordsAsObjects(_recordsValoresPorTipoFrete);
                });
            }

            function onDatasetCreatedNFVinculadas(dataset){
                self.dsNFVinculadas = dataset;
                self.dsNFVinculadas.addCriteriaProvider(getCriteriaNFVinculadas);
                self.dsNFVinculadas.initAndRefresh();
            }

            function onDatasetCreatedFreteLanc(dataset){
                self.dsFatFreteLanc = dataset;
                self.dsFatFreteLanc.addCriteriaProvider(getCriteriaFatFreteLanc);
                self.dsFatFreteLanc.initAndRefresh();
            }

            function onDatagridInfoCarga(datagrid){
                self.dgInfoCarga = datagrid;
            }

            function onDatagridValoresPorTipoFrete(datagrid){
                self.dgVPrest = datagrid;
            }

            function onDatagridNFVinculadas(datagrid){
                self.dgNFVinculadas = datagrid;
            }

            function onDatagridFatFreteLanc(datagrid){
                self.dgFatFreteLanc = datagrid;
            }

            function onDatasetCreatedFinanceiro(dataset){
                self.dsFinaceiro = dataset;
                self.dsFinaceiro.init().then(function(){
                    self.dsFinaceiro.addRecordsAsObjects(_recordsFin);
                });
            }
            
            function onDatagridFinCreate(datagrid){
                self.dgFinaceiro = datagrid;
            }

            function refreshHandlerFin(request){
                return _recordsFinDS;
            }

            function getCriteriaNFVinculadas(){
                return Criteria('this.NUARQUIVO = ?', _nuArquivo);
            }

            function getCriteriaFatFreteLanc(){
                return Criteria('this.NUARQUIVO = ?', _nuArquivo);
            }

        }
        
    ]);