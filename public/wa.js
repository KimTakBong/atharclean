(function(){var OLD='6285351242936';
fetch('https://app.atharclean.id/api/api.php?action=site_wa').then(function(r){return r.json()}).then(function(d){
 var wa=String(d.wa||'').replace(/\D/g,'');if(!wa||wa===OLD)return;
 var fmt='+'+wa.slice(0,2)+' '+wa.slice(2,5)+'-'+wa.slice(5,9)+'-'+wa.slice(9);
 document.querySelectorAll('a[href*="wa.me/'+OLD+'"],a[href*="tel:+'+OLD+'"],a[href*="tel:'+OLD+'"]').forEach(function(a){a.href=a.href.split(OLD).join(wa);});
 var walk=document.createTreeWalker(document.body,NodeFilter.SHOW_TEXT);var n;
 while(n=walk.nextNode()){if(n.nodeValue.indexOf('853-5124-2936')>-1)n.nodeValue=n.nodeValue.split('+62 853-5124-2936').join(fmt).split('0853-5124-2936').join('0'+wa.slice(2,5)+'-'+wa.slice(5,9)+'-'+wa.slice(9)).split('853-5124-2936').join(wa.slice(2,5)+'-'+wa.slice(5,9)+'-'+wa.slice(9));}
 document.addEventListener('click',function(e){var a=e.target.closest('a[href*="wa.me/'+wa+'"]');if(a){window.dataLayer=window.dataLayer||[];dataLayer.push({event:'whatsapp_click',page_path:location.pathname,service:(location.pathname.match(/hydrovakum|ultimate-wash|antibacterial-spray|uv-c-ozone|jasa-cuci-sofa|jasa-vakum-karpet|sterilisasi-ruangan/)||['umum'])[0],location_page:(location.pathname.match(/jakarta|bogor|depok|tangerang|bekasi|surabaya/)||['jabodetabek-surabaya'])[0],cta_position:a.closest('footer')?'footer':a.closest('nav,header')?'header':'konten',link_text:(a.textContent||'').trim().slice(0,60)});}});
}).catch(function(){});})();
