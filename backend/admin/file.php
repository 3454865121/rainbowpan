<?php
include("../includes/common.php");
$title='文件管理';
include './head.php';
if($islogin==1){}else exit("<script language='javascript'>window.location.href='./login.php';</script>");
if(empty($_SESSION['admin_file_csrf'])) $_SESSION['admin_file_csrf'] = bin2hex(random_bytes(16));
?>
<div class="modal" id="modal-store" role="dialog" aria-labelledby="myModalLabel" aria-hidden="true">
	<div class="modal-dialog">
		<div class="modal-content animated flipInX">
			<div class="modal-header">
				<button type="button" class="close" data-dismiss="modal"><span
							aria-hidden="true">&times;</span><span
							class="sr-only">Close</span></button>
				<h4 class="modal-title" id="modal-title">文件信息修改</h4>
			</div>
			<div class="modal-body">
				<form class="form-horizontal" id="form-store">
					<input type="hidden" name="action" id="action"/>
					<input type="hidden" name="id" id="id"/>
					<div class="form-group">
						<label class="col-sm-2 control-label no-padding-right">文件名称</label>
						<div class="col-sm-10">
							<input type="text" class="form-control" name="name" id="name">
						</div>
					</div>
					<div class="form-group">
						<label class="col-sm-2 control-label no-padding-right">文件类型</label>
						<div class="col-sm-10">
							<input type="text" class="form-control" name="type" id="type">
						</div>
					</div>
					<div class="form-group">
						<label class="col-sm-2 control-label no-padding-right">文件大小</label>
						<div class="col-sm-10">
							<input type="text" class="form-control" name="size" id="size" disabled>
						</div>
					</div>
					<div class="form-group">
						<label class="col-sm-2 control-label no-padding-right">文件MD5</label>
						<div class="col-sm-10">
							<input type="text" class="form-control" name="hash" id="hash" disabled>
						</div>
					</div>
					<div class="form-group">
						<label class="col-sm-2 control-label no-padding-right">是否隐藏</label>
						<div class="col-sm-10">
							<select id="hide" name="hide" class="form-control"><option value="0">0_否</option><option value="1">1_是</option></select>
						</div>
					</div>
					<div class="form-group">
						<label class="col-sm-2 control-label no-padding-right">开启密码</label>
						<div class="col-sm-10">
							<select id="ispwd" name="ispwd" class="form-control" onchange="change_ispwd(this)"><option value="0">0_否</option><option value="1">1_是</option></select>
						</div>
					</div>
					<div class="form-group" id="pwd_frame">
						<label class="col-sm-2 control-label no-padding-right">下载密码</label>
						<div class="col-sm-10">
							<input type="text" class="form-control" name="pwd" id="pwd">
						</div>
					</div>
				</form>
			</div>
			<div class="modal-footer">
				<button type="button" class="btn btn-white" data-dismiss="modal">关闭</button>
				<button type="button" class="btn btn-primary" id="store" onclick="save()">保存</button>
			</div>
		</div>
	</div>
</div>
  <div class="container" style="padding-top:70px;">
  <div class="row">
    <div class="col-xs-12 center-block" style="float: none;">
	    <form onsubmit="return searchSubmit()" method="GET" class="form-inline" id="searchToolbar">
	        <div class="form-group">
          <label>搜索</label>
		  <select name="type" class="form-control"><option value="1">文件名</option><option value="2">文件Hash</option><option value="3">文件格式</option><option value="4">上传者IP</option></select>
		    </div>
			<div class="form-group">
			<input type="text" class="form-control" name="kw" placeholder="搜索内容">
			</div>
			<div class="form-group">
			<input type="text" class="form-control" name="uid" style="width: 100px;" placeholder="UID">
			</div>
			<div class="form-group">
			<select id="dstatus" name="dstatus" class="form-control"><option value="-1">全部状态</option><option value="0">正常文件</option><option value="1">已屏蔽文件</option><option value="2">待审核文件</option></select>
		    </div>
			<div class="form-group">
			<select id="lifecycle" name="lifecycle" class="form-control"><option value="-1">全部生命周期</option><option value="0">使用中</option><option value="1">回收站</option><option value="2">已永久移除</option></select>
		    </div>
			<div class="form-group">
			<select id="orderby" name="orderby" class="form-control"><option value="0">默认排序</option><option value="1">按下载量排序</option></select>
		    </div>
			<div class="form-group">
				<button class="btn btn-primary" type="submit"><i class="fa fa-search"></i> 搜索</button>
				<a href="javascript:searchClear()" class="btn btn-default"><i class="fa fa-repeat"></i> 重置</a>
			</div>
			<div class="btn-group" role="group">
				<button type="button" class="btn btn-default dropdown-toggle" data-toggle="dropdown" aria-haspopup="true" aria-expanded="false">批量操作 <span class="caret"></span></button>
				<ul class="dropdown-menu"><li><a href="javascript:operation(0)"><i class="fa fa-trash"></i> 移入回收站</a></li><li><a href="javascript:operation(1)"><i class="fa fa-times-circle"></i> 封禁</a></li><li><a href="javascript:operation(2)"><i class="fa fa-check-circle"></i> 解封</a></li><li><a href="javascript:operation(3)"><i class="fa fa-undo"></i> 恢复</a></li><li><a href="javascript:operation(4)"><i class="fa fa-times"></i> 永久移除</a></li></ul>
			</div>
		</form>
		<table id="listTable">
	  	</table>
    </div>
  </div>
</div>
<script src="../assets/libs/layer/3.1.1/layer.js"></script>
<script src="../assets/js/bootstrap-table.min.js"></script>
<script src="../assets/js/bootstrap-table-page-jump-to.min.js"></script>
<script src="../assets/js/custom.js"></script>
<script>
var adminFileCsrf = <?php echo json_encode($_SESSION['admin_file_csrf'], JSON_HEX_TAG | JSON_HEX_AMP | JSON_HEX_APOS | JSON_HEX_QUOT); ?>;
function escapeHtml(value){
	return String(value == null ? '' : value).replace(/[&<>"']/g, function(c){ return {'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]; });
}
function safeUrl(value){
	var url = String(value || '');
	return /^(https?:\/\/|\/|\.\/|\.\.\/)/i.test(url) && !/^\/\//.test(url) ? url : '#';
}
function isPurged(row){ return !!row.purged_at && row.purged_at !== '0000-00-00 00:00:00'; }
function isTrashed(row){ return !!row.deleted_at && row.deleted_at !== '0000-00-00 00:00:00'; }
function safeAlert(message, icon){ layer.alert(escapeHtml(message || '操作失败'), {icon: icon || 2}); }
function adminWrite(act, data){
	if(Array.isArray(data)) data = data.concat([{name:'csrf_token', value:adminFileCsrf}]);
	else data = $.extend({}, data, {csrf_token:adminFileCsrf});
	return $.ajax({type:'POST', url:'ajax_file.php?act='+encodeURIComponent(act), data:data, dataType:'json'});
}
function writeAndRefresh(act, data, done){
	var loading = layer.load(2, {shade:[0.1,'#fff']});
	adminWrite(act, data).done(function(result){
		if(result.code == 0){ searchSubmit(); if(done) done(); safeAlert(result.msg || '操作成功', 1); }
		else safeAlert(result.msg);
	}).fail(function(){ layer.msg('服务器错误'); }).always(function(){ layer.close(loading); });
}
function askReason(done){
	var box = $('<div>').css('padding','16px');
	$('<p>').text('封禁原因（可空，建议填写，最多500个字符）').appendTo(box);
	var input = $('<textarea class="form-control" rows="4" maxlength="500">').appendTo(box);
	var layero = null;
	layer.open({type:1, title:'封禁文件', area:['min(460px, 95vw)','auto'], content:box[0].outerHTML, btn:['确认封禁','取消'],
		success:function(dom){ layero = dom; },
		yes:function(index){
		var reason = (layero ? layero.find('textarea').val() : input.val()) || '';
		if(Array.from(reason).length > 500){ layer.msg('原因不能超过500个字符'); return; }
		layer.close(index); done(reason);
	}});
}
$(document).ready(function(){
	updateToolbar();
	const defaultPageSize = 15;
	const pageNumber = typeof window.$_GET['pageNumber'] != 'undefined' ? parseInt(window.$_GET['pageNumber']) : 1;
	const pageSize = typeof window.$_GET['pageSize'] != 'undefined' ? parseInt(window.$_GET['pageSize']) : defaultPageSize;

	$("#listTable").bootstrapTable({
		url: 'ajax_file.php?act=fileList',
		method: 'post',
		contentType: 'application/x-www-form-urlencoded',
		pageNumber: pageNumber,
		pageSize: pageSize,
		classes: 'table table-striped table-hover table-bordered',
		columns: [
			{
				field: '',
				checkbox: true
			},
			{
				field: 'id',
				title: 'ID',
				formatter: function(value, row, index) {
					return '<b>'+escapeHtml(value)+'</b>';
				}
			},
			{
				field: 'uid',
				title: '用户',
				formatter: function(value, row, index) {
					return value>0?'<a href="./user.php?type=1&kw='+encodeURIComponent(value)+'" target="_blank">'+escapeHtml(value)+'</a>':'游客';
				}
			},
			{
				field: 'name',
				title: '文件名',
				formatter: function(value, row, index) {
					var name = escapeHtml(value);
					if(isPurged(row) || isTrashed(row)) return name;
					var html = '<a href="'+escapeHtml(safeUrl(row.fileurl))+'" title="点击下载">'+name+'</a>';
					if(row.view && /^(image|audio|video)$/.test(row.view_type)){
						html += ' <button type="button" class="btn btn-link btn-xs file-preview">预览</button>';
					}
					return html;
				},
				events: {'click .file-preview':function(event, value, row){
					if(row.view_type === 'image') showimage(safeUrl(row.viewurl));
					else showfile(Number(row.id), row.view_type);
				}}
			},
			{
				field: 'size',
				title: '文件大小',
				escape: true
			},
			{
				field: 'type',
				title: '文件格式',
				formatter: function(value, row, index) {
					return value ? escapeHtml(value) : '未知';
				}
			},
			{
				field: 'addtime',
				title: '上传日期/上次下载',
				formatter: function(value, row, index) {
					return escapeHtml(value) + '<br/>' + escapeHtml(row.lasttime);
				}
			},
			{
				field: 'ip',
				title: '上传IP/下载量',
				formatter: function(value, row, index) {
					return '<a href="https://m.ip138.com/iplookup.asp?ip='+encodeURIComponent(value)+'" target="_blank" rel="noreferrer">'+escapeHtml(value)+'</a><br/><b>'+escapeHtml(row.count)+'</b>';
				}
			},
			{
				field: 'block',
				title: '状态',
				formatter: function(value, row, index) {
					var status = Number(value), id = Number(row.id);
					var label = status === 2 ? '待审' : (status === 1 ? '封禁' : '正常');
					var tone = status === 2 ? 'warning' : (status === 1 ? 'danger' : 'success');
					var html = isPurged(row) || isTrashed(row)
						? '<span class="label label-'+tone+'">'+label+'</span>'
						: '<a href="javascript:setBlock('+id+','+(status === 0 ? 1 : 0)+')" class="btn btn-xs btn-'+tone+'">'+label+'</a>';
					if(isPurged(row)) html += ' <span class="label label-danger">已永久移除</span>';
					else if(isTrashed(row)) html += ' <span class="label label-default">回收站</span>';
					if(Number(row.private) === 1) html += ' <span class="label label-info">私有</span>';
					if(row.moderation_reason) html += '<br><small>'+escapeHtml(row.moderation_reason)+'</small>';
					return html;
				}
			},
			{
				field: 'status',
				title: '操作',
				formatter: function(value, row, index) {
					var id = Number(row.id);
					var html = '<a href="javascript:auditList('+id+')" class="btn btn-xs btn-default">'+(isPurged(row) ? '查看记录' : '操作记录')+'</a>';
					if(isPurged(row)) return html;
					if(isTrashed(row)) return html+' <a href="javascript:restoreFile('+id+')" class="btn btn-xs btn-success">恢复</a> <a href="javascript:purgeFile('+id+')" class="btn btn-xs btn-danger">永久移除</a>';
					return '<a href="javascript:editframe('+id+')" class="btn btn-xs btn-info">编辑</a> <a href="'+escapeHtml(safeUrl(row.pageurl))+'" class="btn btn-xs btn-warning" target="_blank" rel="noopener">查看</a> <a href="javascript:delFile('+id+')" class="btn btn-xs btn-danger">移入回收站</a> '+html;
				}
			},
		],
	})
})

function change_ispwd(obj){
	if($(obj).val()==1){
		$('#pwd_frame').show()
	}else{
		$('#pwd_frame').hide()
	}
}
function setBlock(id,status) {
	if(status === 1) askReason(function(reason){ writeAndRefresh('setBlock', {id:id,status:status,reason:reason}); });
	else writeAndRefresh('setBlock', {id:id,status:status,reason:''});
}
function editframe(id){
	var ii = layer.load(2, {shade:[0.1,'#fff']});
	$.ajax({
		type : 'GET',
		url : 'ajax_file.php?act=getFileInfo&id='+id,
		dataType : 'json',
		success : function(data) {
			layer.close(ii);
			if(data.code == 0){
				$("#modal-store").modal('show');
				$("#action").val("edit");
				$("#form-store #id").val(data.id);
				$("#form-store #name").val(data.name);
				$("#form-store #type").val(data.type);
				$("#form-store #size").val(data.size2+" ("+data.size+" 字节)");
				$("#form-store #hash").val(data.hash);
				$("#form-store #hide").val(data.hide);
				if(data.pwd==null||data.pwd==""){
					$("#form-store #ispwd").val(0);
					$("#form-store #pwd").val("");
					$('#pwd_frame').hide()
				}else{
					$("#form-store #ispwd").val(1);
					$("#form-store #pwd").val(data.pwd);
					$('#pwd_frame').show()
				}
			}else{
				safeAlert(data.msg)
			}
		},
		error:function(data){
			layer.msg('服务器错误');
		}
	});
}
function save(){
	if($("#name").val()==''){
		layer.alert('请确保各项不能为空！');return false;
	}
	writeAndRefresh('saveFileInfo', $("#form-store").serializeArray(), function(){ $("#modal-store").modal('hide'); });
}
function delFile(id) {
	if(window.confirm('确定将此文件移入回收站？之后可恢复。')) writeAndRefresh('delFile', {id:id});
}
function restoreFile(id){
	if(window.confirm('确定恢复此文件？封禁状态将保留。')) writeAndRefresh('restoreFile', {id:id});
}
function confirmPurge(done){
	var confirmation = window.prompt('永久移除后逻辑上不可恢复，物理文件保留。请输入“永久移除”确认：');
	if(confirmation === null) return;
	if(confirmation !== '永久移除'){ layer.msg('确认文字不匹配'); return; }
	done(confirmation);
}
function purgeFile(id){
	confirmPurge(function(confirmation){ writeAndRefresh('purgeFile', {id:id,confirm:confirmation}); });
}
function operation(status){
	var selected = $('#listTable').bootstrapTable('getSelections');
	if(selected.length === 0){ layer.msg('未选中文件', {time:1500}); return; }
	var labels = ['移入回收站','封禁','解封','恢复','永久移除'];
	if(!window.confirm('确定'+labels[status]+'选中的'+selected.length+'个文件？'+(status === 0 ? '之后可恢复。' : status === 4 ? '此操作逻辑上不可恢复，物理文件保留。' : ''))) return;
	var data = {checkbox: selected.map(function(row){ return row.id; }), status:status, reason:'', confirm:''};
	if(status === 1) askReason(function(reason){ data.reason = reason; writeAndRefresh('operation', data); });
	else if(status === 4) confirmPurge(function(confirmation){ data.confirm = confirmation; writeAndRefresh('operation', data); });
	else writeAndRefresh('operation', data);
}
function auditList(id){
	var loading = layer.load(2, {shade:[0.1,'#fff']});
	$.ajax({type:'GET',url:'ajax_file.php',data:{act:'auditList',id:id},dataType:'json'}).done(function(data){
		if(data.code != null && data.code != 0){ safeAlert(data.msg); return; }
		var box = $('<div>').css({padding:'16px',maxHeight:'60vh',overflowY:'auto'});
		var logs = Array.isArray(data.logs) ? data.logs : [];
		if(!logs.length) $('<p>').text('暂无操作记录').appendTo(box);
		logs.forEach(function(log){
			var item = $('<div>').css({borderBottom:'1px solid #ddd',padding:'8px 0'}).appendTo(box);
			$('<strong>').text(log.action == null ? '' : String(log.action)).appendTo(item);
			$('<div>').text('管理员：'+(log.admin == null ? '' : log.admin)+' · 时间：'+(log.created_at || '')).appendTo(item);
			$('<div>').css({whiteSpace:'pre-wrap',wordBreak:'break-all'}).text('原因：'+(log.reason || '（无）')).appendTo(item);
		});
		layer.open({type:1,title:'文件 #'+Number(id)+' 操作记录',area:['min(640px, 95vw)','auto'],content:box[0].outerHTML});
	}).fail(function(){ layer.msg('服务器错误'); }).always(function(){ layer.close(loading); });
}
function showfile(id, type) {
	if(type == 'image'){
		view_image();
	}else if(type == 'audio'){
		if($(window).width() >= 1200){
			var area = ['50%','120px'];
		}else if($(window).width() >= 992){
			var area = ['75%','120px'];
		}else if($(window).width() >= 768){
			var area = ['95%','120px'];
		}else{
			var area = ['100%','120px'];
		}
	}else if(type == 'video'){
		if($(window).width() >= 1200){
			var area = ['50%', '60%'];
		}else if($(window).width() >= 992){
			var area = ['75%', '70%'];
		}else if($(window).width() >= 768){
			var area = ['95%', '75%'];
		}else{
			var area = ['100%', '55%'];
		}
	}
	layer.open({
	   type: 2,
	   title: '文件预览',
	   shadeClose: true,
	   area: area,
	   content: './file-view.php?id='+id
	});
}
function showimage(resourcesUrl){
	var ii = layer.load(2, {shade:[0.1,'#fff']});
    var img = new Image();
    img.onload = function () {//避免图片还未加载完成无法获取到图片的大小。
        //避免图片太大，导致弹出展示超出了网页显示访问，所以图片大于浏览器时下窗口可视区域时，进行等比例缩小。
        var max_height = $(window).height() - 200;
        var max_width = $(window).width();

        //rate1，rate2，rate3 三个比例中取最小的。
        var rate1 = max_height / img.height;
        var rate2 = max_width / img.width;
        var rate3 = 1;
        var rate = Math.min(rate1, rate2, rate3);
        //等比例缩放
        var imgHeight = img.height * rate; //获取图片高度
        var imgWidth = img.width * rate; //获取图片宽度

		var imgHtml = '<div id="showimg" style="width:'+imgWidth+'px; height:'+imgHeight+'px;"></div>';
		img.style = 'width:100%';
        //弹出层
		layer.close(ii);
        layer.open({
            type:1,
            shade: 0.6,
            title: false,
            area: ['auto', 'auto'],
            shadeClose: true,
            content: imgHtml,
			success: function(){
				$("#showimg").append(img)
			}
        });
    }
	img.onerror = function(){ layer.close(ii);layer.msg('图片加载错误'); }
    img.src = resourcesUrl;
}

</script>