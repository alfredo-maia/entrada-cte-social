angular
    .module('EntradaCTeApp')
    .controller('PopUpAnexosCTeController', ['$scope', 'data', '$popupInstance', 'i18n', 'MessageUtils', 'ServiceProxy', 'DoubleFacePanelConstants', 'SkFileInputConstant', 'SkApplicationInstance', 'UrlUtils', 
        function ($scope, data, $popupInstance, i18n, MessageUtils, ServiceProxy, DoubleFacePanelConstants, SkFileInputConstant, SkApplicationInstance, UrlUtils) {
            
            var self = this;

            //var _nuArquivo = data.NUARQUIVO;
            var _nuArquivos = data.nuArquivos;
            //var _pkRegistro = _nuArquivo + '_ImportacaoXMLNotas';

            var KEY_SESSION = "ANEXO_SISTEMA";
            var isFileSelected = false;

            self.podeAdicionar = false;
            self.podeRemover = false;
            self.podeVisualizar = false;

            self.chaveArquivo = 'ANEXO_IMPORTACAOXMLCTE';
            self.anexoValue = undefined;

            self.descricao;

            self.dsAnexosCTe;
            self.dgAnexosCTe;

            self.salvar = salvar;
            self.cancelar = cancelar;
            self.adicionar = adicionar;
            self.remover = remover;
            self.visualizar = visualizar;

            self.onDoubleFacePanelCreated = onDoubleFacePanelCreated;

            self.beforeUpload = beforeUpload;
            self.onUploadFinished = onUploadFinished;

            self.onDatasetCreated = onDatasetCreated;
            self.onDatagridLoaded = onDatagridLoaded;

            init();

            function init(){
                self.podeAdicionar = SkApplicationInstance.hasAuthorization('PADDANEXO');
                self.podeRemover = SkApplicationInstance.hasAuthorization('PREMANEXO');
                self.podeVisualizar = SkApplicationInstance.hasAuthorization('PVISANEXO');

                if(!angular.isArray(_nuArquivos)){
                    _nuArquivos = [_nuArquivos];
                }
            }

            function bytesToSize(bytes){
                var sizes = ['Bytes', 'KB', 'MB', 'GB', 'TB'];
                if(bytes == 0) return 0;

                var i = parseInt(Math.floor(Math.log(bytes) / Math.log(1024)));

                if(sizes[i] == 'Bytes' || sizes[i] == 'KB') return 0;

                return bytes / Math.pow(1024, i);
            }

            function camposValidados(){

                if(angular.isUndefined(self.descricao)){
                    MessageUtils.showAlert('Preencha o campo Descrição');
                    return false;
                }
                
                if(angular.isUndefined(self.anexoValue)){
                    MessageUtils.showAlert('Informe um arquivo do tipo (PDF/Word/Excel), e menor que 2MB');
                    return false;
                }

                var extPermitidas = ['pdf', 'doc', 'docx', 'xls', 'xlsx'];

                if(typeof extPermitidas.find(function(ext){ return self.anexoValue.name.split('.').pop() == ext; }) == 'undefined') {
                    MessageUtils.showAlert('Arquivo inválido.</br>Informe um arquivo do tipo (PDF/Word/Excel), e menor que 2MB');
                    return false;
                }

                if(bytesToSize(self.anexoValue.size) > 2.0){
                    MessageUtils.showError('Arquivo não pode ser maior que 2MB');
                    return false;
                }

                return true;
            }

            function salvar(){

                if(!camposValidados()){
                    return;
                }

                _nuArquivos.forEach(function(nuArquivo){

                    var paramsElem ={
                        params: {
                            pkEntity: nuArquivo.NUARQUIVO,
                            keySession: self.chaveArquivo,
                            nameEntity: 'ImportacaoXMLNotas',
                            description: self.descricao,
                            keyAttach: self.chaveArquivo,
                            typeAcess: 'ALL',
                            typeApres: 'GLO',
                            nuAttach: "",
                            nameAttach: self.anexoValue.name,
                            link: null,
                            fileSelect: isFileSelected ? 1 : 0,
                            oldFile : ""
                        }
                    };

                    ServiceProxy.callService('mge@AnexoSistemaSP.salvar', 
                        paramsElem
                    ).then(function(result){
                        var nuAttach = result.responseBody.chave.valor;

                        self.dsAnexosCTe.refresh();

                        if(!angular.isUndefined(nuAttach) && nuAttach != null){
                            self.dblFacePanelAnexo.setSelectedIndex(DoubleFacePanelConstants.GRID_FACE);
                            resetFields();
                        }
                    });
                });
            }

            function cancelar(){
                resetFields();
                self.dblFacePanelAnexo.setSelectedIndex(DoubleFacePanelConstants.GRID_FACE);
            }

            function adicionar(){
                resetFields();

                self.dblFacePanelAnexo.setSelectedIndex(DoubleFacePanelConstants.FORM_FACE);
            }

            function remover(){
                var records = self.dsAnexosCTe.getSelectedRecordsAsObjects();

                if(records.length == 0){
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                if(!angular.isArray(records)){
                    records = [records];
                }

                var tam = records.length;
                var msg = 'Deseja realmente excluir o anexo selecionado ?';

                if(tam > 1){
                    msg = 'Deseja realmente excluir os anexos selecionados ?';
                }

                MessageUtils.simpleConfirm('Atenção', msg)
                    .then(function(sim){ 

                        records.forEach(function(record){

                            var nuAttach = record['NUATTACH'];
                            var pkRegistro = record['PKREGISTRO'];
                            var nomeArquivo = record['NOMEARQUIVO'];
                            var chaveArquivo = record['CHAVEARQUIVO'];
                                
                            ServiceProxy.callService('mge@AnexoSistemaSP.excluir', {
                                paramsDelete:{
                                    nuAttach: nuAttach,
                                    pkEntity: pkRegistro,
                                    nameEntity: 'ImportacaoXMLNotas',
                                    nameAttach: nomeArquivo,
                                    keyAttach: chaveArquivo
                                }
                            }).result;
                        });

                        self.dsAnexosCTe.refresh();

                    },function(nao){
                            
                    });
            }

            function visualizar(){

                var records = self.dsAnexosCTe.getSelectedRecordsAsObjects();

                if(records.length == 0){
                    MessageUtils.showError(i18n('definicoes.EntradaCTe.msgNenhumRegistroSelecionado'))
                    return;
                }

                var record = records[0];
                var nuAttach = record['NUATTACH'];

                ServiceProxy.callService("entrada_cte@EntradasCTeSP.visualizarAnexo", {
                    params: {
                        nuAttach: Number(nuAttach)
                    }
                }).then(function(result){
                    var chave = result.responseBody.chave;
                    lancaJanelaAnexo(chave.valor, '_blank');
            	});
            }

            function lancaJanelaAnexo(chave, janela){
                var url = UrlUtils.getUrlBase() + '/mge/visualizadorArquivos.mge?chaveArquivo=' + chave;
                window.open(url, janela);
            }

            function resetFields(){
                self.descricao = undefined;
                self.anexoValue = undefined;
                isFileSelected = false;
            }

            function onDoubleFacePanelCreated(dblFacePanelAnexo){
                self.dblFacePanelAnexo = dblFacePanelAnexo;
            }

            function beforeUpload(){
                isFileSelected = false;
            }

            function onUploadFinished($state, $component){
                if(!angular.isUndefined($state) && $state == SkFileInputConstant.UPLOAD_SUCCESS){
                    isFileSelected = true;
                    return;
                }

                isFileSelected = false;
            }

            function onDatasetCreated(dataset){
                self.dsAnexosCTe = dataset;
                self.dsAnexosCTe.addCriteriaProvider(getCriteria);
                self.dsAnexosCTe.initAndRefresh();
            }

            function onDatagridLoaded(datagrid){
                self.dgAnexosCTe = datagrid;
            }

            function getCriteria(){

                var criteria = Criteria();

                //criteria.append("this.PKREGISTRO = " + "'" + _pkRegistro + "'");
                criteria.append("this.PKREGISTRO IN(");

                var temVirgula = false;

                _nuArquivos.forEach(function(nuArquvo){

                    var _pkRegistro = nuArquvo.NUARQUIVO + '_ImportacaoXMLNotas';

                    if(temVirgula){
                        criteria.append(",");
                    }

                    criteria.append("'" + _pkRegistro + "'");

                    temVirgula = true;
                });

                criteria.append(")");

                return criteria;
                
            }
        }
        
    ]);
