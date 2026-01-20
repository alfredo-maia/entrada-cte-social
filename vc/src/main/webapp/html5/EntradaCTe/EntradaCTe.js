angular
    .module('EntradaCTeApp', ['snk'])
    .service('EntradaCTeAppUtils', [
        function () {

            var self = this;
            self.getObjectValue = getObjectValue;

            function getObjectValue(value) {
                try {
                    return value.$;
                } catch (e) {
                    return null;
                }
            }
        }
    ])
    .controller('EntradaCTeController', ['SkPesquisaService', 'i18n', 'ObjectUtils', 'SkApplicationInstance', 'Criteria', 'StringUtils', 'ArrayUtils', 'DateUtils', 'MessageUtils', 'UrlUtils', 'SanPopup', 'AngularUtil', 'ServiceProxy', 'EntradaCTeAppUtils', '$scope', '$timeout', 'DatasetEvents',
        function (SkPesquisaService, i18n, ObjectUtils, SkApplicationInstance, Criteria, StringUtils, ArrayUtils, DateUtils, MessageUtils, UrlUtils, SanPopup, AngularUtil, ServiceProxy, EntradaCTeAppUtils, $scope, $timeout, DatasetEvents) {
            var self = this;

            ObjectUtils.implements(self, IDatagridInterceptor);

            self.actionDsCTeRecebidoCtx = null;

            /* Filtros laterais*/
            self.isOpenNavFilter = true;
            self.chkEsconderPainel = false;

            self.habilitaBotaoConfig = false;
            self.habilitaBotaoLerChaveCTe = false;
            self.habilitaBotaoDownloadXml = false;
            self.habilitaBotaoOcorrenciaTransporte = false;
            self.podeExcluirNFRecebidas = false;
            self.habilitaBtnAnexo = false;

            self.dsCTeRecebido;
            self.dsCTeReceber;
            self.gridCTeRecebido;
            self.gridCTeReceber;

            /*Variáveis*/
            self.resourceID = SkApplicationInstance.getResourceID();
            self.gridConfigCTeRecebido = self.resourceID + '.gridConfigCTeRecebido';
            self.gridConfigCTeReceber = self.resourceID + '.gridConfigCTeReceber';

            var _prefsMgeConfig = self.resourceID + ".config.pref.cte";

            //Variaveis de filtro da tela
            self.periodoDtEmissaoIni;
            self.periodoDtEmissaoFin;
            self.periodoDtRecebimentoIni;
            self.periodoDtRecebimentoFin;
            self.codEmp;
            self.codParcForn;
            self.codParcCliente;
            self.nroNota;
            self.codCFOP;
            self.chaveCTe;
            self.chaveNFe;

            /*Funçoes da tela*/
            self.initLayout = initLayout;
            self.atualizarGrid = atualizarGrid;
            self.closeFilters = closeFilters;
            self.lerChaveCTe = lerChaveCTe;
            self.downloadXML = downloadXML;
            self.removerRegistroEntrada = removerRegistroEntrada;
            self.openPopUpVisualizarDadosXml = openPopUpVisualizarDadosXml;
            self.openPopUpOcorrenciaTransp = openPopUpOcorrenciaTransp;
            self.openPopUpConfiguracao = openPopUpConfiguracao;
            self.openPopUpAnexos = openPopUpAnexos;
            self.abrirCentral = abrirCentral;
            self.getCriteriaFornecedorTransportador = getCriteriaFornecedorTransportador;
            self.getCriteriaCliente = getCriteriaCliente;

            // Funcoes IDatagridInterceptor
            self.acceptColumnField = acceptColumnField;

            self.onDatasetRecebidoCreated = onDatasetRecebidoCreated;
            self.onDatasetReceberCreated = onDatasetReceberCreated;
            self.onDatagridRecebidoLoaded = onDatagridRecebidoLoaded;
            self.onDatagridReceberLoaded = onDatagridReceberLoaded;

            function initLayout() {
                self.habilitaBotaoConfig = SkApplicationInstance.hasAuthorization('HBOTAOCFG');
                self.habilitaBotaoLerChaveCTe = SkApplicationInstance.hasAuthorization('HBTNLERCH');
                self.habilitaBotaoDownloadXml = SkApplicationInstance.hasAuthorization('HBTNDOWX');
                self.habilitaBotaoOcorrenciaTransporte = SkApplicationInstance.hasAuthorization('HBTNOCORT');

                self.podeExcluirNFRecebidas = SkApplicationInstance.hasAuthorization('PEXCNFREC');

                var podeAdicionarAnex = SkApplicationInstance.hasAuthorization('PADDANEXO');
                var podeRemoverAnex = SkApplicationInstance.hasAuthorization('PREMANEXO');
                var podeVisualizarAnex = SkApplicationInstance.hasAuthorization('PVISANEXO');

                if (podeAdicionarAnex || podeRemoverAnex || podeVisualizarAnex) {
                    self.habilitaBtnAnexo = true;
                }

                loadFiltrosLaterais();
                loadPrefConfig();
            }

            function atualizarGrid() {

                if (!validaPodeAtualizar()) {
                    MessageUtils.showError('Verifique se os filtros de Dt.Emissão, Prev.Chegada, e/ou Data de Recebimento estão preenchidos!');
                    return;
                }

                if (!StringUtils.isEmpty(self.chaveCTe) && self.chaveCTe.length < 44) {
                    MessageUtils.showAlert('Chave CTe não pode ser menor que 44 digitos!');
                    return;
                }

                if (!StringUtils.isEmpty(self.chaveNFe) && self.chaveNFe.length < 44) {
                    MessageUtils.showAlert('Chave NFe não pode ser menor que 44 digitos!');
                    return;
                }

                salvarFiltrosLaterais();

                refreshOnDatasets();

                if (self.chkEsconderPainel) {
                    closeFilters();
                }
            }

            function closeFilters() {
                self.isOpenNavFilter = false;
            }

            function lerChaveCTe() {
                openPopUpLeituraChave('C');
            }

            function downloadXML(dataset) {

                var records = dataset.getSelectedRecordsAsObjects();

                if (records.length == 0) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                var arquivos = [];

                for (var i = 0; i < records.length; i++) {
                    var record = records[i];
                    arquivos.push({ NUARQUIVO: record['NUARQUIVO'] });
                }

                var param = {
                    "nuArquivos": arquivos
                };

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.downloadXML', {
                    params: param
                }).then(function (response) {

                    var chaveAcesso = response.responseBody.chave;

                    var url = UrlUtils.getUrlBase() + '/mge/visualizadorArquivos.mge?chaveArquivo=' + EntradaCTeAppUtils.getObjectValue(chaveAcesso);
                    window.open(url, '_blank');

                }, function (error) {
                });
            }


            function loadFiltrosLaterais() {
                SkApplicationInstance.loadMgeConfig(self.resourceID + '.filtros.user').then(
                    function (config) {

                        var dtNow = DateUtils.getToday();

                        if (config.config) {

                            self.periodoDtEmissaoIni = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.dtEmissIni)) ? null : config.config.dtEmissIni.$;
                            self.periodoDtEmissaoFin = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.dtEmissFin)) ? null : config.config.dtEmissFin.$;

                            self.periodoDtRecebimentoIni = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.dtRecebimentoIni)) ? null : config.config.dtRecebimentoIni.$;
                            self.periodoDtRecebimentoFin = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.dtRecebimentoFin)) ? null : config.config.dtRecebimentoFin.$;

                            self.nroNota = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.nroNota)) ? null : config.config.nroNota.$;
                            self.codEmp = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.codEmp)) ? null : Number(config.config.codEmp.$);
                            self.codParcForn = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.codParcForn)) ? null : Number(config.config.codParcForn.$);
                            self.codParcCliente = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.codParcCliente)) ? null : Number(config.config.codParcCliente.$);
                            self.codCFOP = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.codCFOP)) ? null : config.config.codCFOP.$;
                            self.chaveCTe = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.chaveCTe)) ? null : config.config.chaveCTe.$;
                            self.chaveNFe = angular.isUndefined(EntradaCTeAppUtils.getObjectValue(config.config.chaveNFe)) ? null : config.config.chaveNFe.$;
                            self.chkEsconderPainel = angular.isUndefined(config.config.chkEsconderPainel) ? false : StringUtils.toBoolean(config.config.chkEsconderPainel.$);
                        } else {
                            self.chkEsconderPainel = false;
                        }


                        $timeout(function () {
                            loadFieldDescription('Empresa', self.codEmp, 'codEmpId');
                            loadFieldDescription('Parceiro', self.codParcForn, 'codParcFornId');
                            loadFieldDescription('Parceiro', self.codParcCliente, 'codParcClienteId');
                            loadFieldDescription('ClassificacaoFiscalOperacao', self.codCFOP, 'codCFOPId');
                        });
                    })
            }

            function loadFieldDescription(entityName, codValue, inputId) {

                if (angular.isDefined(codValue) && codValue != null && !isNaN(Number(codValue)) && Number(codValue) > 0) {
                    SkPesquisaService.loadSuggestionsByPk(entityName, codValue, undefined, undefined, { showFinderError: false })
                        .then(function (entity) {
                            var entityData = entity.data[0];

                            if (entityData) {
                                var elemementoctrl = AngularUtil.getControllerFromElement(document.getElementById(inputId));

                                if (elemementoctrl) {
                                    elemementoctrl.setCodeValue(codValue);
                                    elemementoctrl.modify();
                                    elemementoctrl.setDescriptionValue(entity.data[0][entity.descriptionField]);
                                }
                            }
                        });
                }
            }

            function salvarFiltrosLaterais() {
                var params = {
                    config: {
                        chave: self.resourceID + '.filtros.user',
                        tipo: 'T',
                        dtEmissIni: { $: self.periodoDtEmissaoIni },
                        dtEmissFin: { $: self.periodoDtEmissaoFin },
                        dtRecebimentoIni: { $: self.periodoDtRecebimentoIni },
                        dtRecebimentoFin: { $: self.periodoDtRecebimentoFin },
                        nroNota: { $: self.nroNota },
                        codEmp: { $: self.codEmp },
                        codParcForn: { $: self.codParcForn },
                        codParcCliente: { $: self.codParcCliente },
                        codCFOP: { $: self.codCFOP },
                        chaveCTe: { $: self.chaveCTe },
                        chaveNFe: { $: self.chaveNFe },
                        chkEsconderPainel: { $: self.chkEsconderPainel }
                    }
                };

                ServiceProxy.callService("mge@SystemUtilsSP.saveConf", params)
                    .then(function () {
                    });
            }

            function openPopUpLeituraChave(tipo) {

                self.popupCodBarrasPedido = SanPopup.open({
                    title: StringUtils.substitute(i18n('definicoes.EntradaCTe.titlePopUpLeituraChave'), "CTe"),
                    templateUrl: 'html5/EntradaCTe/popup/PopUpLerChaveCTe.tpl.html',
                    controller: 'PopUpLerChaveCTeController',
                    okBtnLabel: i18n('definicoes.EntradaCTe.finalizar'),
                    cancelBtnLabel: i18n('Geral.buttonCancelar'),
                    controllerAs: 'ctrl',
                    grayBG: true,
                    size: 'md',
                    height: 'auto',
                    resolve: {
                        data: {
                            tipoReg: tipo,
                            finishHandler: function () {
                                refreshOnDatasets();
                            },
                            closeHandler: function () {

                            }
                        }
                    }
                }).result.then(function () {
                    refreshOnDatasets();
                });
            }

            function validaPodeAtualizar() {

                var podeAtualizar = false;

                if (!StringUtils.isEmpty(self.periodoDtEmissaoIni) || !StringUtils.isEmpty(self.periodoDtEmissaoFin)) {
                    podeAtualizar = true;
                }

                if (!StringUtils.isEmpty(self.periodoDtRecebimentoIni) || !StringUtils.isEmpty(self.periodoDtRecebimentoFin)) {
                    podeAtualizar = true;
                }

                return podeAtualizar;
            }

            function refreshOnDatasets() {

                if (!validaPodeAtualizar()) {
                    return;
                }

                if (!StringUtils.isEmpty(self.chaveCTe) && self.chaveCTe.length < 44) {
                    return;
                }

                if (!StringUtils.isEmpty(self.chaveNFe) && self.chaveNFe.length < 44) {
                    return;
                }

                self.dsCTeReceber.refresh();
                self.dsCTeRecebido.refresh();
            }

            function acceptColumnField(fieldMD, fieldName) {

                if (ArrayUtils.isIn(['FGCOLOR', 'BKCOLOR'], fieldMD.name)) {
                    return false;
                }

                return true;
            }

            function getCriteria() {

                var criteria = Criteria();

                var dtNow = DateUtils.getToday();

                var periodoDtEmissaoIniParam = StringUtils.isEmpty(self.periodoDtEmissaoIni) ? null : DateUtils.formatDate(self.periodoDtEmissaoIni);
                var periodoDtEmissaoFinParam = StringUtils.isEmpty(self.periodoDtEmissaoFin) ? null : DateUtils.formatDate(self.periodoDtEmissaoFin);

                var periodoDtRecebimentoIniParam = StringUtils.isEmpty(self.periodoDtRecebimentoIni) ? null : DateUtils.formatDate(self.periodoDtRecebimentoIni);
                var periodoDtRecebimentoFinParam = StringUtils.isEmpty(self.periodoDtRecebimentoFin) ? null : DateUtils.formatDate(self.periodoDtRecebimentoFin);

                var nroNotaParam = StringUtils.isEmpty(self.nroNota) ? 'NULL' : Number(self.nroNota);
                var codEmpParam = StringUtils.isEmpty(self.codEmp) ? 'NULL' : Number(self.codEmp);
                var codParcFornParam = StringUtils.isEmpty(self.codParcForn) ? 'NULL' : Number(self.codParcForn);
                var codParcClienteParam = StringUtils.isEmpty(self.codParcCliente) ? 'NULL' : Number(self.codParcCliente);
                var codTranspPriParam = StringUtils.isEmpty(self.codTranspPri) ? 'NULL' : Number(self.codTranspPri);

                if (nroNotaParam == 'NULL' && codEmpParam == 'NULL' && codParcFornParam == 'NULL' && codParcClienteParam == 'NULL' && StringUtils.isEmpty(self.codCFOP) && periodoDtEmissaoIniParam == null && periodoDtEmissaoFinParam == null && periodoDtRecebimentoIniParam == null && periodoDtRecebimentoFinParam == null) {
                    criteria.append("0=0");

                    return criteria;
                }

                if (periodoDtEmissaoIniParam != null) {
                    criteria.and('TRUNC(this.DHEMISS) >= ?');

                    if (typeof periodoDtEmissaoIniParam === 'date' || typeof periodoDtEmissaoIniParam === 'object') {
                        periodoDtEmissaoIniParam = DateUtils.formatDate(periodoDtEmissaoIniParam);
                    }

                    criteria.addParameter(Criteria.buildParameter('D', periodoDtEmissaoIniParam));
                }

                if (periodoDtEmissaoFinParam != null) {

                    if (typeof periodoDtEmissaoFinParam === 'date' || typeof periodoDtEmissaoFinParam === 'object') {
                        periodoDtEmissaoFinParam = DateUtils.formatDate(periodoDtEmissaoFinParam);
                    }

                    criteria.and('TRUNC(this.DHEMISS) <= ?');
                    criteria.addParameter(Criteria.buildParameter('D', periodoDtEmissaoFinParam));
                }

                if (periodoDtRecebimentoIniParam != null) {
                    criteria.and('TRUNC(this.DHRECEB) >= ?');

                    if (typeof periodoDtRecebimentoIniParam === 'date' || typeof periodoDtRecebimentoIniParam === 'object') {
                        periodoDtRecebimentoIniParam = DateUtils.formatDate(periodoDtRecebimentoIniParam);
                    }

                    criteria.addParameter(Criteria.buildParameter('D', periodoDtRecebimentoIniParam));
                }

                if (periodoDtRecebimentoFinParam != null) {
                    criteria.and('TRUNC(this.DHRECEB) <= ?');

                    if (typeof periodoDtRecebimentoFinParam === 'date' || typeof periodoDtRecebimentoFinParam === 'object') {
                        periodoDtRecebimentoFinParam = DateUtils.formatDate(periodoDtRecebimentoFinParam);
                    }

                    criteria.addParameter(Criteria.buildParameter('D', periodoDtRecebimentoFinParam));
                }

                criteria.and('(this.NUMNOTA = ' + nroNotaParam + ' OR ' + nroNotaParam + ' IS NULL)');
                criteria.and('(this.CODEMP = ' + codEmpParam + ' OR ' + codEmpParam + ' IS NULL)');
                criteria.and('(this.CODPARC = ' + codParcFornParam + ' OR ' + codParcFornParam + ' IS NULL)');
                criteria.and('(this.CODTRANSPPRI = ' + codTranspPriParam + ' OR ' + codTranspPriParam + ' IS NULL)');

                if (angular.isDefined(self.chaveCTe) && !StringUtils.isEmpty(self.chaveCTe)) {
                    criteria.and("this.CHAVECTE = '" + self.chaveCTe + "'");
                }

                if (angular.isDefined(self.chaveNFe) && !StringUtils.isEmpty(self.chaveNFe)) {
                    criteria.and("EXISTS(SELECT 1 FROM AD_VWNFVINCTESC NFE WHERE NFE.CHAVECTE = this.CHAVECTE AND NFE.CHAVENFE = '" + self.chaveNFe + "')");
                }

                if (self.codCFOP != null && !StringUtils.isEmpty(self.codCFOP)) {
                    criteria.and("this.CFOPXML LIKE ignoreCase(?)", "%".concat(self.codCFOP).concat("%"));
                }

                if (codParcClienteParam != 'NULL' && !isNaN(codParcClienteParam) && Number(codParcClienteParam) > 0) {
                    criteria.and('EXISTS( SELECT 1 FROM TGFCAB CAB INNER JOIN TGFPAR PAR ON PAR.CODPARC = CAB.CODPARC INNER JOIN AD_SOCIALCTENFESLIG NFE ON NFE.CHAVENFE = CAB.CHAVENFE WHERE NFE.CHAVECTE = this.CHAVECTE AND PAR.CODPARC = ' + Number(codParcClienteParam) + ' AND NFE.CHAVECTE = this.CHAVECTE)');
                }

                return criteria;
            }

            function getPrevistasCriteria() {

                var criteria = Criteria();

                var periodoDtEmissaoIniParam = StringUtils.isEmpty(self.periodoDtEmissaoIni) ? null : DateUtils.formatDate(self.periodoDtEmissaoIni);
                var periodoDtEmissaoFinParam = StringUtils.isEmpty(self.periodoDtEmissaoFin) ? null : DateUtils.formatDate(self.periodoDtEmissaoFin);

                var nroNotaParam = StringUtils.isEmpty(self.nroNota) ? 'NULL' : Number(self.nroNota);
                var codEmpParam = StringUtils.isEmpty(self.codEmp) ? 'NULL' : Number(self.codEmp);
                var codParcFornParam = StringUtils.isEmpty(self.codParcForn) ? 'NULL' : Number(self.codParcForn);
                var codParcClienteParam = StringUtils.isEmpty(self.codParcCliente) ? 'NULL' : Number(self.codParcCliente);
                var codTranspPriParam = StringUtils.isEmpty(self.codTranspPri) ? 'NULL' : Number(self.codTranspPri);

                if (periodoDtEmissaoIniParam != null) {
                    criteria.and('TRUNC(this.DHEMISS) >= ?');

                    if (typeof periodoDtEmissaoIniParam === 'date' || typeof periodoDtEmissaoIniParam === 'object') {
                        periodoDtEmissaoIniParam = DateUtils.formatDate(periodoDtEmissaoIniParam);
                    }

                    criteria.addParameter(Criteria.buildParameter('D', periodoDtEmissaoIniParam));
                }

                if (periodoDtEmissaoFinParam != null) {

                    if (typeof periodoDtEmissaoFinParam === 'date' || typeof periodoDtEmissaoFinParam === 'object') {
                        periodoDtEmissaoFinParam = DateUtils.formatDate(periodoDtEmissaoFinParam);
                    }

                    criteria.and('TRUNC(this.DHEMISS) <= ?');
                    criteria.addParameter(Criteria.buildParameter('D', periodoDtEmissaoFinParam));
                }

                criteria.and('(this.NUMNOTA = ' + nroNotaParam + ' OR ' + nroNotaParam + ' IS NULL)');
                criteria.and('(this.CODEMP = ' + codEmpParam + ' OR ' + codEmpParam + ' IS NULL)');
                criteria.and('(this.CODPARC = ' + codParcFornParam + ' OR ' + codParcFornParam + ' IS NULL)');
                criteria.and('(this.CODTRANSPPRI = ' + codTranspPriParam + ' OR ' + codTranspPriParam + ' IS NULL)');

                if (angular.isDefined(self.chaveCTe) && !StringUtils.isEmpty(self.chaveCTe)) {
                    criteria.and("this.CHAVECTE = '" + self.chaveCTe + "'");
                }

                if (angular.isDefined(self.chaveNFe) && !StringUtils.isEmpty(self.chaveNFe)) {
                    criteria.and("EXISTS(SELECT 1 FROM AD_VWNFVINCTESC NFE WHERE NFE.CHAVECTE = this.CHAVECTE AND NFE.CHAVENFE = '" + self.chaveNFe + "')");
                }

                if (self.codCFOP != null && !StringUtils.isEmpty(self.codCFOP)) {
                    criteria.and("this.CFOPXML LIKE ignoreCase(?)", "%".concat(self.codCFOP).concat("%"));
                }

                if (codParcClienteParam != 'NULL' && !isNaN(codParcClienteParam) && Number(codParcClienteParam) > 0) {
                    criteria.and('EXISTS( SELECT 1 FROM TGFCAB CAB INNER JOIN TGFPAR PAR ON PAR.CODPARC = CAB.CODPARC INNER JOIN AD_SOCIALCTENFESLIG NFE ON NFE.CHAVENFE = CAB.CHAVENFE WHERE NFE.CHAVECTE = this.CHAVECTE AND PAR.CODPARC = ' + Number(codParcClienteParam) + ')');
                }

                return criteria;
            }


            function removerRegistroEntrada() {

                if (!self.podeExcluirNFRecebidas) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.usuSemPermParaRemoverRegistroEntrada'))
                    return;
                }

                var records = self.dsCTeRecebido.getSelectedRecordsAsObjects();

                if (records.length == 0) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                var record = records[0];
                var nuArquivo = record['NUARQUIVO'];

                MessageUtils.simpleConfirm(i18n('definicoes.EntradaCTe.msgDesejaExcluirRegistroSelecionado'))
                    .then(function (sim) {
                        var param = {
                            "nuArquivo": nuArquivo
                        };

                        ServiceProxy.callService('entrada_cte@EntradasCTeSP.validarExclusaoNFRecebidas', {
                            params: param
                        }).then(function (response) {

                            refreshOnDatasets();

                        }, function (error) {
                        });
                    }, function (nao) {

                    });
            }

            function openPopUpVisualizarDadosXml(dataset) {

                var records = dataset.getSelectedRecordsAsObjects();

                if (records.length == 0) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                var record = records[0];
                var nuArquivo = record['NUARQUIVO'];

                var param = {
                    "nuArquivo": nuArquivo
                };

                ServiceProxy.callService('entrada_cte@EntradasCTeSP.visualizarDadosXML', {
                    params: param
                }).then(function (response) {

                    SanPopup.open({
                        title: i18n('definicoes.EntradaCTe.visualizarDadosXml'),
                        templateUrl: 'html5/EntradaCTe/popup/PopUpVisualizarDadosXml.tpl.html',
                        controller: 'PopUpVisualizarDadosXmlController',
                        showBtnOk: false,
                        showBtnCancel: false,
                        controllerAs: 'ctrl',
                        grayBG: false,
                        size: 'lg',
                        height: '768',
                        windowClass: 'popUpVisualizarXml',
                        resolve: {
                            data: {
                                nuArquivo: nuArquivo,
                                recordsCab: response.responseBody.records,
                                isClickXMLRecebido: dataset != null && dataset.getEntityName() == 'AD_VWCTERECEBIDO'
                            }
                        }
                    }).result;

                }, function (error) {
                });
            }

            function openPopUpOcorrenciaTransp() {

                var records = self.dsCTeRecebido.getSelectedRecordsAsObjects();

                if (records.length == 0) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                var recordsSelected = {
                    recebidos: []
                }

                records.forEach(function (record) {
                    recordsSelected.recebidos.push({
                        chaveCTe: record['CHAVECTE'],
                        codEmp: record['CODEMP']
                    });
                });

                SanPopup.open({
                    title: i18n('definicoes.EntradaCTe.ocorrenciasTransporte'),
                    templateUrl: 'html5/EntradaCTe/popup/PopUpOcorrenciasTransporte.tpl.html',
                    controller: 'PopUpOcorrenciasTransporteController',
                    showBtnOk: true,
                    showBtnCancel: false,
                    controllerAs: 'ctrl',
                    grayBG: false,
                    size: 'md',
                    resolve: {
                        data: {
                            recebidos: recordsSelected,
                            onCreateOcorrencia: function (popup) {
                                MessageUtils.showInfo('Ocorrências geradas!').then(
                                    function () {
                                        popup.success();
                                    }
                                );
                            }
                        }
                    }
                }).result;
            }

            function openPopUpConfiguracao() {
                SanPopup.open({
                    title: i18n('Comercial.ImportacaoXMLNotas.titlePopupPreferenciaCTe'),
                    templateUrl: 'html5/EntradaCTe/popup/PopUpConfiguracao.tpl.html',
                    controller: 'PopUpConfiguracaoController',
                    controllerAs: 'ctrl',
                    showBtnOk: true,
                    showBtnCancel: true,
                    okBtnLabel: i18n("Geral.lblSalvar"),
                    cancelBtnLabel: i18n("Geral.lblCancelar"),
                    size: 'lg',
                    resolve: {
                        data: {
                            configPrefCTe: self.configPrefCTe
                        }
                    }
                }).result.then(function (result) {
                    self.configPrefCTe = result;

                    savePrefConfig();

                    MessageUtils.showInfo(MessageUtils.TITLE_INFORMATION, 'Preferências foram salvas!');
                });
            }

            function openPopUpAnexos(dataset) {

                var records = dataset.getSelectedRecordsAsObjects();

                if (records.length == 0) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                //var record = records[0];
                //var nuArquivo = record['NUARQUIVO'];

                SanPopup.open({
                    title: i18n('definicoes.EntradaCTe.anexos'),
                    templateUrl: 'html5/EntradaCTe/popup/PopUpAnexosCTe.tpl.html',
                    controller: 'PopUpAnexosCTeController',
                    showBtnOk: false,
                    showBtnCancel: false,
                    controllerAs: 'ctrl',
                    grayBG: false,
                    size: 'md',
                    resolve: {
                        data: {
                            nuArquivos: records,
                            //NUARQUIVO: nuArquivo
                        }
                    }
                }).result;
            }

            function abrirCentral(dataset) {
                var records = dataset.getSelectedRecordsAsObjects();

                if (records.length == 0) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                if (records.length > 1) {
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.selecioneApenasUmRegistro'))
                    return;
                }

                let nuNota = dataset.getFieldValueAsString("NUNOTA");

                if (!StringUtils.isEmpty(nuNota)) {
                    SkApplicationInstance.openApp('br.com.sankhya.com.mov.CentralNotas', { NUNOTA: dataset.getFieldValue("NUNOTA") });
                }
            }

            function savePrefConfig() {
                SkApplicationInstance.saveMgeConfig(_prefsMgeConfig, self.configPrefCTe, 0);
            }

            function loadPrefConfig() {
                SkApplicationInstance.loadMgeConfig(_prefsMgeConfig, 0)
                    .then((result) => {
                        let config = result?.config;
                        if (config != null) {
                            self.configPrefCTe = config;
                        }
                    })
            }

            function getCriteriaFornecedorTransportador() {
                var criteria = Criteria();
                criteria.append('this.ATIVO = \'S\' AND this.TRANSPORTADORA = \'S\'');

                return criteria;
            }

            function getCriteriaCliente() {
                var criteria = Criteria();
                criteria.append('this.ATIVO = \'S\' AND this.CLIENTE = \'S\'');

                return criteria;
            }

            function onDatasetRecebidoCreated(dataset) {
                self.dsCTeRecebido = dataset;
                self.actionDsCTeRecebidoCtx = new DatasetActionButtonContext(dataset);
                self.dsCTeRecebido.addEventListener(DatasetEvents.ON_METADATA_UPDATED, function (evt) {
                    self.dsCTeRecebido.getFieldsMetadata().forEach(function (field) {

                        if (angular.isDefined(field) && field.name != 'ALIQICMS' && (field.name == 'QTDNFVINCTE' || field.name == 'QTDDEST' || field.userType == 'F')) {
                            if (angular.isUndefined(field.properties)) {
                                field.properties = [];
                            }

                            field.properties.push({ name: 'gridFooterOper', value: 'sum' });
                        }
                    });
                })
                self.dsCTeRecebido.addCriteriaProvider(getCriteria);
                self.dsCTeRecebido.initAndRefresh();
            }

            function onDatasetReceberCreated(dataset) {
                self.dsCTeReceber = dataset;
                self.dsCTeReceber.addEventListener(DatasetEvents.ON_METADATA_UPDATED, function (evt) {
                    self.dsCTeReceber.getFieldsMetadata().forEach(function (field) {

                        if (angular.isDefined(field) && field.name != 'ALIQICMS' && (field.name == 'QTDNFVINCTE' || field.name == 'QTDDEST' || field.userType == 'F')) {
                            if (angular.isUndefined(field.properties)) {
                                field.properties = [];
                            }

                            field.properties.push({ name: 'gridFooterOper', value: 'sum' });
                        }
                    });
                })
                self.dsCTeReceber.addCriteriaProvider(getPrevistasCriteria);
                self.dsCTeReceber.initAndRefresh();
            }

            function onDatagridRecebidoLoaded(datagrid) {
                self.gridCTeRecebido = datagrid;
            }

            function onDatagridReceberLoaded(datagrid) {
                self.gridCTeReceber = datagrid;
            }
        }
    ]);
