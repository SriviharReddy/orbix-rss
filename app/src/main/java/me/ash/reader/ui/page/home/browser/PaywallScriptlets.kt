package me.ash.reader.ui.page.home.browser

import java.util.Locale

internal object PaywallScriptletBuilder {
    fun build(scriptlets: List<PaywallScriptlet>, procedures: List<PaywallProceduralRule>): String {
        val js = StringBuilder(4096)
        js.append(PROLOGUE)
        for (scriptlet in scriptlets) {
            val snippet = snippetFor(scriptlet)
            if (snippet.isNotBlank()) {
                js.append("\ntry{").append(snippet).append("}catch(e){}")
            }
        }
        if (procedures.isNotEmpty()) {
            js.append("\ntry{").append(proceduralSnippet(procedures)).append("}catch(e){}")
        }
        js.append("\n})();")
        return js.toString()
    }

    private fun snippetFor(scriptlet: PaywallScriptlet): String {
        val name = scriptlet.name
        val args = scriptlet.args
        return when (name) {
            "set", "set-constant", "trusted-set-constant" -> setSnippet(args)
            "aopr", "abort-on-property-read" -> abortPropertySnippet(args)
            "aeld", "addEventListener-defuser" -> addEventListenerDefuserSnippet(args)
            "no-fetch-if", "nofetch-if" -> noFetchIfSnippet(args)
            "set-local-storage-item" -> setLocalStorageSnippet(args)
            "cookie-remover", "remove-cookie" -> cookieRemoverSnippet(args)
            "json-prune" -> jsonPruneSnippet(args)
            "ra", "remove-attr" -> removeAttrSnippet(args)
            "rc", "remove-class" -> removeClassSnippet(args)
            "rpnt", "remove-node-text" -> removeNodeTextSnippet(args)
            "trusted-replace-fetch-response", "trusted-rpfr" -> replaceFetchResponseSnippet(args)
            "trusted-replace-xhr-response" -> replaceXhrResponseSnippet(args)
            else -> ""
        }
    }

    private fun setSnippet(args: List<String>): String {
        val path = args.getOrNull(0).orEmpty()
        if (path.isEmpty()) return ""
        val value = args.getOrNull(1) ?: "undefined"
        return "trapChain(${jsString(path)},function(){var v=parseConst(${jsString(value)});" +
            "return {configurable:true,enumerable:true,get:function(){return v;},set:function(){}};});"
    }

    private fun abortPropertySnippet(args: List<String>): String {
        val path = args.getOrNull(0).orEmpty()
        if (path.isEmpty()) return ""
        return "trapChain(${jsString(path)},function(){return {configurable:true,enumerable:true," +
            "get:function(){throw new ReferenceError('orbix');},set:function(){}};});"
    }

    private fun addEventListenerDefuserSnippet(args: List<String>): String {
        val type = args.getOrNull(0).orEmpty()
        if (type.isEmpty()) return ""
        val needle = args.getOrNull(1).orEmpty()
        return """
            (function(){
            var orig=EventTarget.prototype.addEventListener;
            if(!orig)return;
            EventTarget.prototype.addEventListener=function(type,fn,opts){
            try{
            var te=parsePattern(${jsString(type)});
            var hit=te?te.test(String(type)):String(type)===${jsString(type)};
            if(hit){
            if(${if (needle.isEmpty()) "false" else "true"}){
            var s='';
            try{s=String(fn&&(fn.name||fn.toString()));}catch(e){}
            try{if(!s&&fn)s=String(fn);}catch(e){}
            if(!matchesPattern(${jsString(needle)},s)) return orig.apply(this,arguments);
            }
            return;
            }
            }catch(e){}
            return orig.apply(this,arguments);
            };
            })();
        """.trimIndent()
    }

    private fun noFetchIfSnippet(args: List<String>): String {
        val conditions = args.filter { it.isNotBlank() }
        if (conditions.isEmpty()) return ""
        val array = conditions.joinToString(",", "[", "]") { jsString(it) }
        return """
            (function(){
            var orig=W.fetch;
            if(typeof orig!=='function')return;
            W.fetch=function(input,init){
            try{
            var url='',method='GET',headers=null;
            if(typeof input==='string'){url=input;}
            else if(input){url=input.url||String(input);method=input.method||method;headers=input.headers||null;}
            if(init){if(init.method)method=init.method;if(init.headers)headers=init.headers;}
            var conds=$array;
            for(var i=0;i<conds.length;i++){if(fetchNeedleMatch(conds[i],url,method,headers))return Promise.reject(new TypeError('Failed to fetch'));}
            }catch(e){}
            return orig.apply(this,arguments);
            };
            })();
        """.trimIndent()
    }

    private fun setLocalStorageSnippet(args: List<String>): String {
        val key = args.getOrNull(0).orEmpty()
        if (key.isEmpty()) return ""
        val value = args.getOrNull(1) ?: ""
        val isRemove = value == "\$remove\$"
        return """
            (function(){
            var key=${jsString(key)},val=${jsString(value)},re=parsePattern(${jsString(key)}),remove=$isRemove;
            function run(){
            try{
            var ls=W.localStorage;if(!ls)return;
            var sv=(val==='{}')?'{}':String(parseConst(val));
            var keys=[];for(var i=0;i<ls.length;i++)keys.push(ls.key(i));
            var found=false;
            for(var j=0;j<keys.length;j++){
            var k=keys[j];var match=re?re.test(k):k===key;
            if(!match)continue;
            found=true;
            if(remove)ls.removeItem(k);else ls.setItem(k,sv);
            }
            if(!remove&&!found&&!re)ls.setItem(key,sv);
            }catch(e){}
            }
            safe(run);onReady(run);
            })();
        """.trimIndent()
    }

    private fun cookieRemoverSnippet(args: List<String>): String {
        val pattern = args.getOrNull(0).orEmpty()
        if (pattern.isEmpty()) return ""
        return """
            (function(){
            var pat=${jsString(pattern)};
            function run(){
            try{
            var cookies=D.cookie?D.cookie.split(';'):[];
            var host=location.hostname;
            var base=host.split('.');var root=base.length>2?'.'+base.slice(-2).join('.'):host;
            for(var i=0;i<cookies.length;i++){
            var c=cookies[i];var eq=c.indexOf('=');var name=(eq<0?c:c.slice(0,eq)).trim();
            if(!name||!matchesPattern(pat,name))continue;
            var exp='expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
            D.cookie=name+'=; '+exp;
            D.cookie=name+'=; '+exp+'; domain='+host;
            D.cookie=name+'=; '+exp+'; domain=.'+host;
            if(root!==host)D.cookie=name+'=; '+exp+'; domain='+root;
            }
            }catch(e){}
            }
            safe(run);onReady(run);
            D.addEventListener('click',function(){delay(run,50);},true);
            D.addEventListener('keydown',function(){delay(run,50);},true);
            setInterval(function(){safe(run);},2000);
            })();
        """.trimIndent()
    }

    private fun jsonPruneSnippet(args: List<String>): String {
        val prunePaths = args.getOrNull(0).orEmpty().split(' ').filter { it.isNotBlank() }
        if (prunePaths.isEmpty()) return ""
        val needlePaths = args.getOrNull(1).orEmpty().split(' ').filter { it.isNotBlank() }
        val pruneArray = prunePaths.joinToString(",", "[", "]") { jsString(it) }
        val needleArray = needlePaths.joinToString(",", "[", "]") { jsString(it) }
        return """
            (function(){
            var PRUNE=$pruneArray,NEEDLE=$needleArray;
            function findOwner(root,path,prune){
            var owner=root,chain=String(path);
            while(true){
            if(!owner||typeof owner!=='object')return false;
            var pos=chain.indexOf('.');
            if(pos===-1){
            if(!prune)return Object.prototype.hasOwnProperty.call(owner,chain);
            if(Object.prototype.hasOwnProperty.call(owner,chain)){delete owner[chain];return true;}
            return false;
            }
            var prop=chain.slice(0,pos);
            if(!Object.prototype.hasOwnProperty.call(owner,prop))return false;
            owner=owner[prop];chain=chain.slice(pos+1);
            }
            }
            function process(obj){
            try{
            if(!obj||typeof obj!=='object')return obj;
            var copy=null;
            for(var i=0;i<NEEDLE.length;i++){if(!findOwner(obj,NEEDLE[i],false))return obj;}
            for(var j=0;j<PRUNE.length;j++){if(findOwner(obj,PRUNE[j],true))copy=obj;}
            return copy===null?obj:copy;
            }catch(e){return obj;}
            }
            var orig=JSON.parse;
            if(typeof orig==='function'){
            JSON.parse=function(){var r=orig.apply(this,arguments);return process(r);};
            }
            if(W.Response&&Response.prototype&&Response.prototype.json){
            var oj=Response.prototype.json;
            Response.prototype.json=function(){return oj.apply(this,arguments).then(process);};
            }
            })();
        """.trimIndent()
    }

    private fun removeAttrSnippet(args: List<String>): String {
        val attrs = args.getOrNull(0).orEmpty().split('|').map { it.trim() }.filter { it.isNotEmpty() }
        if (attrs.isEmpty()) return ""
        val selector = args.getOrNull(1).orEmpty().ifBlank { "*" }
        val stay = args.getOrNull(2).orEmpty().contains("stay")
        val attrArray = attrs.joinToString(",", "[", "]") { jsString(it) }
        return """
            (function(){
            var ATTRS=$attrArray,SEL=${jsString(selector)},STAY=$stay;
            function clean(){
            try{
            var nodes=D.querySelectorAll(SEL);
            for(var i=0;i<nodes.length;i++){
            for(var j=0;j<ATTRS.length;j++){
            try{if(nodes[i].hasAttribute(ATTRS[j]))nodes[i].removeAttribute(ATTRS[j]);}catch(e){}
            }
            }
            }catch(e){}
            }
            safe(clean);onReady(clean);delay(clean,1200);
            W.addEventListener('load',function(){safe(clean);},true);
            if(STAY&&W.MutationObserver){
            try{var mo=new MutationObserver(function(){clean();});mo.observe(D.documentElement||D,{subtree:true,childList:true,attributes:true,attributeFilter:ATTRS});}catch(e){}
            }
            })();
        """.trimIndent()
    }

    private fun removeClassSnippet(args: List<String>): String {
        val tokens = args.getOrNull(0).orEmpty().split('|').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ""
        val selector = args.getOrNull(1).orEmpty().ifBlank { "*" }
        val stay = args.getOrNull(2).orEmpty().contains("stay")
        val tokenArray = tokens.joinToString(",", "[", "]") { jsString(it) }
        return """
            (function(){
            var TOKENS=$tokenArray,SEL=${jsString(selector)},STAY=$stay;
            function clean(){
            try{
            var nodes=D.querySelectorAll(SEL);
            for(var i=0;i<nodes.length;i++){
            for(var j=0;j<TOKENS.length;j++){
            try{if(nodes[i].classList)nodes[i].classList.remove(TOKENS[j]);}catch(e){}
            }
            }
            }catch(e){}
            }
            safe(clean);onReady(clean);delay(clean,1200);
            W.addEventListener('load',function(){safe(clean);},true);
            if(STAY&&W.MutationObserver){
            try{var mo=new MutationObserver(function(){clean();});mo.observe(D.documentElement||D,{subtree:true,childList:true,attributes:true,attributeFilter:['class']});}catch(e){}
            }
            })();
        """.trimIndent()
    }

    private fun removeNodeTextSnippet(args: List<String>): String {
        val nodeName = args.getOrNull(0).orEmpty().trim().lowercase(Locale.US)
        val pattern = args.getOrNull(1).orEmpty()
        if (nodeName.isEmpty() || pattern.isEmpty()) return ""
        val replacement = args.getOrNull(2).orEmpty()
        val limit = args.getOrNull(4)?.trim()?.toIntOrNull() ?: 0
        val maxCount = if (limit > 0) limit else -1
        return """
            (function(){
            var NAME=${jsString(nodeName)},PAT=${jsString(pattern)},REP=${jsString(replacement)},MAX=$maxCount;
            var re=parsePattern(PAT);
            if(re){if(!re.global)re=new RegExp(re.source,re.flags+'g');}
            else re=new RegExp(reEsc(PAT),'g');
            function patch(el){
            if(!el||el.nodeType!==1)return;
            if(String(el.tagName||'').toLowerCase()!==NAME)return;
            var cur='';
            try{cur=el.textContent||'';}catch(e){return;}
            if(!cur)return;
            re.lastIndex=0;
            if(!re.test(cur)){re.lastIndex=0;return;}
            re.lastIndex=0;
            var count=0;
            var next=cur.replace(re,function(m){if(MAX>=0&&count>=MAX)return m;count++;return REP;});
            if(next!==cur){try{el.textContent=next;}catch(e){}}
            }
            function scan(root){
            try{
            if(!root)return;
            if(root.nodeType===1)patch(root);
            var list=root.querySelectorAll?root.querySelectorAll(NAME):[];
            for(var i=0;i<list.length;i++)patch(list[i]);
            }catch(e){}
            }
            function full(){scan(D);}
            safe(full);onReady(full);delay(full,500);W.addEventListener('load',function(){safe(full);},true);
            try{
            var oa=Node.prototype.appendChild;
            Node.prototype.appendChild=function(node){try{patch(node);}catch(e){}return oa.call(this,node);};
            var oi=Node.prototype.insertBefore;
            Node.prototype.insertBefore=function(node,ref){try{patch(node);}catch(e){}return oi.call(this,node,ref);};
            }catch(e){}
            if(W.MutationObserver){
            try{var mo=new MutationObserver(function(ms){for(var i=0;i<ms.length;i++){var added=ms[i].addedNodes;for(var j=0;j<added.length;j++)scan(added[j]);}});mo.observe(D.documentElement||D,{subtree:true,childList:true});}catch(e){}
            }
            })();
        """.trimIndent()
    }

    private fun replaceFetchResponseSnippet(args: List<String>): String {
        val pattern = args.getOrNull(0).orEmpty()
        if (pattern.isEmpty()) return ""
        val replacement = args.getOrNull(1).orEmpty()
        val urlPattern = args.getOrNull(2).orEmpty()
        return """
            (function(){
            var PAT=${jsString(pattern)},REP=${jsString(replacement)},URLPAT=${jsString(urlPattern)};
            function matchUrl(u){
            if(!URLPAT)return true;
            var r=parsePattern(URLPAT);
            if(r)return r.test(u);
            return String(u).toLowerCase().indexOf(String(URLPAT).toLowerCase())!==-1;
            }
            function repl(text){
            var r=parsePattern(PAT);
            if(r){if(!r.global)r=new RegExp(r.source,r.flags+'g');return text.replace(r,function(){return REP;});}
            return text.split(PAT).join(REP);
            }
            var orig=W.fetch;if(typeof orig!=='function')return;
            W.fetch=function(input,init){
            var url='';try{url=typeof input==='string'?input:(input&&input.url)||String(input);}catch(e){}
            if(!matchUrl(url))return orig.apply(this,arguments);
            var p=orig.apply(this,arguments);
            return p.then(function(resp){
            try{
            if(!resp||typeof resp.clone!=='function')return resp;
            var clone=resp.clone();
            return clone.text().then(function(text){
            var out;try{out=repl(text);}catch(e){return resp;}
            if(out===text)return resp;
            var headers=new Headers(resp.headers);headers.delete('content-length');
            return new Response(out,{status:resp.status,statusText:resp.statusText,headers:headers});
            }).catch(function(){return resp;});
            }catch(e){return resp;}
            });
            };
            })();
        """.trimIndent()
    }

    private fun replaceXhrResponseSnippet(args: List<String>): String {
        val pattern = args.getOrNull(0).orEmpty()
        if (pattern.isEmpty()) return ""
        val replacement = args.getOrNull(1).orEmpty()
        val urlPattern = args.getOrNull(2).orEmpty()
        return """
            (function(){
            var PAT=${jsString(pattern)},REP=${jsString(replacement)},URLPAT=${jsString(urlPattern)};
            function matchUrl(u){
            if(!URLPAT)return true;
            var r=parsePattern(URLPAT);
            if(r)return r.test(u);
            return String(u).toLowerCase().indexOf(String(URLPAT).toLowerCase())!==-1;
            }
            function repl(text){
            var r=parsePattern(PAT);
            if(r){if(!r.global)r=new RegExp(r.source,r.flags+'g');return text.replace(r,function(){return REP;});}
            return text.split(PAT).join(REP);
            }
            if(!W.XMLHttpRequest||!XMLHttpRequest.prototype)return;
            var XP=XMLHttpRequest.prototype;
            var descT=Object.getOwnPropertyDescriptor(XP,'responseText');
            var descR=Object.getOwnPropertyDescriptor(XP,'response');
            var origOpen=XP.open;
            XP.open=function(method,url){try{this.__orbixUrl=String(url);}catch(e){}return origOpen.apply(this,arguments);};
            function maybe(xhr,val){
            if(typeof val!=='string')return val;
            try{if(!matchUrl(xhr.__orbixUrl||''))return val;return repl(val);}catch(e){return val;}
            }
            if(descT&&descT.get){try{Object.defineProperty(XP,'responseText',{configurable:true,enumerable:descT.enumerable,get:function(){return maybe(this,descT.get.call(this));}});}catch(e){}}
            if(descR&&descR.get){try{Object.defineProperty(XP,'response',{configurable:true,enumerable:descR.enumerable,get:function(){var v=descR.get.call(this);return maybe(this,v);}});}catch(e){}}
            })();
        """.trimIndent()
    }

    private fun proceduralSnippet(procedures: List<PaywallProceduralRule>): String {
        val rules = procedures.joinToString(",") { rule ->
            "{" + "b:" + jsString(rule.baseSelector) +
                ",u:" + jsString(rule.upwardArg) +
                ",t:" + jsString(rule.trailingSuffix) + "}"
        }
        return """
            (function(){
            var RULES=[$rules];
            function apply(){
            for(var i=0;i<RULES.length;i++){
            var r=RULES[i];var nodes;
            try{nodes=D.querySelectorAll(r.b);}catch(e){continue;}
            for(var j=0;j<nodes.length;j++){
            var el=nodes[j],target=null;
            if(/^\d+$/.test(r.u)){
            var n=parseInt(r.u,10);target=el;
            while(n-->0&&target)target=target.parentElement;
            }else{
            var cur=el?el.parentElement:null;
            while(cur){
            try{if(cur.matches&&cur.matches(r.u)){target=cur;break;}}catch(e){}
            cur=cur.parentElement;
            }
            }
            if(!target)continue;
            if(r.t){try{if(!target.matches(r.t))continue;}catch(e){}}
            try{target.style.setProperty('display','none','important');}catch(e){}
            }
            }
            }
            var pending=false;
            function schedule(){if(pending)return;pending=true;setTimeout(function(){pending=false;safe(apply);},120);}
            safe(apply);onReady(apply);W.addEventListener('load',function(){safe(apply);},true);
            if(W.MutationObserver){try{var mo=new MutationObserver(schedule);mo.observe(D.documentElement||D,{subtree:true,childList:true});}catch(e){}}
            })();
        """.trimIndent()
    }

    private fun jsString(value: String): String {
        val sb = StringBuilder(value.length + 16)
        sb.append('"')
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\u2028' -> sb.append("\\u2028")
                '\u2029' -> sb.append("\\u2029")
                else -> if (c.code < 0x20) sb.append("\\u").append(c.code.toString(16).padStart(4, '0')) else sb.append(c)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private val PROLOGUE = """
        (function(){
        'use strict';
        var W=window,D=document;
        if(W.__orbixPbApplied)return;W.__orbixPbApplied=true;
        function safe(fn){try{fn();}catch(e){}}
        function onReady(fn){if(D.readyState==='loading'){D.addEventListener('DOMContentLoaded',function(){safe(fn);},{once:true});}else{safe(fn);}}
        function delay(fn,ms){setTimeout(function(){safe(fn);},ms);}
        function parseConst(v){v=String(v);
        if(v==='undefined')return undefined;
        if(v==='true')return true;
        if(v==='false')return false;
        if(v==='null')return null;
        if(v==='noopFunc')return function(){};
        if(v==='trueFunc')return function(){return true;};
        if(v==='falseFunc')return function(){return false;};
        if(v==='noopPromiseResolve')return function(){return Promise.resolve();};
        if(v==='noopPromiseReject')return function(){return Promise.reject();};
        if(v==='emptyArr')return [];
        if(v==='emptyObj')return {};
        if(v==='')return '';
        if(/^-?\d+(\.\d+)?${'$'}/.test(v))return Number(v);
        try{return JSON.parse(v);}catch(e){}
        if((v[0]==='"'&&v[v.length-1]==='"')||(v[0]==="'"&&v[v.length-1]==="'"))return v.slice(1,-1);
        return v;
        }
        function trapChain(path,makeLeaf){
        var parts=String(path).split('.');
        function install(owner,idx){
        if(!owner)return;
        var prop=parts[idx];
        if(idx===parts.length-1){try{Object.defineProperty(owner,prop,makeLeaf());}catch(e){}return;}
        var existing;
        try{existing=owner[prop];}catch(e){}
        if(existing!==undefined&&existing!==null&&(typeof existing==='object'||typeof existing==='function')){install(existing,idx+1);return;}
        var holder={v:existing};
        var placeholder={};
        install(placeholder,idx+1);
        try{
        Object.defineProperty(owner,prop,{configurable:true,enumerable:true,
        get:function(){var v=holder.v;return (v!==undefined&&v!==null&&(typeof v==='object'||typeof v==='function'))?v:placeholder;},
        set:function(v){if(v!==undefined&&v!==null&&(typeof v==='object'||typeof v==='function')){install(v,idx+1);holder.v=v;}}
        });
        }catch(e){}
        }
        install(W,0);
        }
        function parsePattern(raw){raw=String(raw).trim();
        if(raw.length>=2&&raw[0]==='/'){
        var last=raw.lastIndexOf('/');
        if(last>0){try{return new RegExp(raw.slice(1,last),raw.slice(last+1));}catch(e){}}
        }
        return null;
        }
        function matchesPattern(raw,str){var re=parsePattern(raw);
        if(re){try{return re.test(str);}catch(e){return false;}}
        return String(str).toLowerCase().indexOf(String(raw).toLowerCase())!==-1;
        }
        function reEsc(s){var o='';for(var i=0;i<s.length;i++){var c=s[i];o+='\\^${'$'}.*+?()[]{}|'.indexOf(c)>=0?'\\'+c:c;}return o;}
        function fetchNeedleMatch(arg,url,method,headers){
        var tokens=String(arg).trim().split(/\s+/);
        for(var i=0;i<tokens.length;i++){
        var tok=tokens[i];var colon=tok.indexOf(':');
        if(colon>0&&/^[a-zA-Z-]+${'$'}/.test(tok.slice(0,colon))){
        var prop=tok.slice(0,colon).toLowerCase(),pat=tok.slice(colon+1);
        if(prop==='method'){if(!matchesPattern(pat,method))return false;}
        else if(prop==='headers'){
        var found=false;
        if(headers){try{
        if(typeof headers.forEach==='function'&&typeof headers.get==='function'){
        headers.forEach(function(v,k){if(String(k).toLowerCase().indexOf(pat.toLowerCase())!==-1||matchesPattern(pat,k+'='+v))found=true;});
        }else{
        for(var k in headers){if(Object.prototype.hasOwnProperty.call(headers,k)&&(String(k).toLowerCase().indexOf(pat.toLowerCase())!==-1||matchesPattern(pat,k+'='+headers[k])))found=true;}
        }
        }catch(e){}}
        if(!found)return false;
        }else{if(!matchesPattern(pat,String(arg)))return false;}
        }else{if(!matchesPattern(tok,url))return false;}
        }
        return true;
        }
    """.trimIndent()
}
