// channels.json içindeki YouTube kaynaklarını, uygulamanın kullandığı sayfanın aynısıyla
// gerçek bir Chrome'da açar ve oynatıcının ne dediğini yazar. Yayın adresi çıkarmaz.
// Sonuç yalnızca bu makineden (ve onun ülkesinden) görüleni gösterir.
const fs = require('fs');
const { chromium } = require('playwright');

// Karşılaştırma: kanalın o günkü canlı videosu (2027-01-02) doğrudan video kimliğiyle.
const VIDEOS = { 'kanal-d': 'aF0JHlI5VJ0', atv: 'HAgaEC2CMyM', 'show-tv': 'WxeHEn5N1vk',
  'star-tv': '82O6yOy_XwE', tv2: 'RroNEvQ0Wuo', 'trt-haber': 'wQyRme4Sans', ntv: 'pqq5c6k70kk',
  'cnn-turk': '6N8_r2uwLEc', 'a-haber': 'LQwQwLysG2c', 'tgrt-haber': 'WX29nlgdqho',
  'ulke-tv': 'ZjNKzPq0Fww', 'sozcu-tv': 'ztmY_cCtUl0', 'a-spor': 'fxYtDJahTuM',
  haberturk: 'LKrcsLN1-n0', kontrol: 'M7lc1UVf-VE' };

const ORIGIN = 'https://com.ahmet.canlitv';
const flags = 'enablejsapi=1&autoplay=1&playsinline=1&rel=0&fs=0&origin=' + ORIGIN;

const page = (src) => `<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="referrer" content="strict-origin-when-cross-origin">
<style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>
</head><body>
<iframe id="p" src="${src.replace(/&/g, '&amp;')}" allow="autoplay; encrypted-media"
  referrerpolicy="strict-origin-when-cross-origin"></iframe>
<script>
var player, log = {ready:false, states:[], error:null};
function onYouTubeIframeAPIReady(){player=new YT.Player('p',{events:{
  onReady:function(e){log.ready=true;e.target.mute();e.target.playVideo();},
  onStateChange:function(e){log.states.push(e.data);},
  onError:function(e){log.error=e.data;}}});}
</script>
<script src="https://www.youtube.com/iframe_api"></script>
</body></html>`;

async function probe(browser, src) {
  const context = await browser.newContext({ locale: 'tr-TR', viewport: { width: 960, height: 540 } });
  const tab = await context.newPage();
  await tab.route(ORIGIN + '/', (r) => r.fulfill({ contentType: 'text/html; charset=utf-8', body: page(src) }));
  try {
    await tab.goto(ORIGIN + '/');
    await tab.waitForFunction('log.error !== null || log.states.includes(1)', null, { timeout: 25000 }).catch(() => {});
    const first = await tab.evaluate('player && player.getCurrentTime ? player.getCurrentTime() : 0');
    await tab.waitForTimeout(5000);
    const result = await tab.evaluate(
      '({...log, time: player && player.getCurrentTime ? player.getCurrentTime() : 0})');
    const frame = tab.frames().find((f) => f.url().includes('/embed/'));
    const text = frame ? await frame.evaluate(() => document.body.innerText).catch(() => '') : '';
    return {
      playing: result.error === null && result.states.includes(1) && result.time > first,
      ready: result.ready, states: result.states.join(''), error: result.error,
      text: text.replace(/\s+/g, ' ').slice(0, 160),
    };
  } catch (e) {
    return { playing: false, failure: String(e).slice(0, 160) };
  } finally {
    await context.close();
  }
}

(async () => {
  const { channels } = JSON.parse(fs.readFileSync(process.argv[2] || 'channels/channels.json'));
  const browser = await chromium.launch({ headless: false, channel: 'chrome', args: ['--autoplay-policy=no-user-gesture-required'] });
  for (const channel of channels) {
    const source = channel.sources.find((s) => s.type === 'youtube');
    if (!source) continue;
    const id = (source.url.match(/channel\/(UC[\w-]{22})/) || [])[1];
    if (!id) continue;
    const src = `https://www.youtube.com/embed/live_stream?channel=${id}&${flags}`;
    console.log('SONUC ' + JSON.stringify({ channel: channel.id, ...(await probe(browser, src)) }));
  }
  for (const [channel, video] of Object.entries(VIDEOS)) {
    const src = `https://www.youtube.com/embed/${video}?${flags}`;
    console.log('VIDEO ' + JSON.stringify({ channel, ...(await probe(browser, src)) }));
  }
  await browser.close();
})();
