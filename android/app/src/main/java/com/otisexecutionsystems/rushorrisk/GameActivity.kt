package com.otisexecutionsystems.rushorrisk

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.media.MediaPlayer
import android.os.Bundle
import android.util.Log
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import kotlin.math.*

class GameActivity : Activity() {
    private data class VirtualControl(val id: Int,val label: String,val bounds: RectF,val enabled: Boolean=true)
    private lateinit var game: ArcadeView
    private var music: MediaPlayer? = null
    private val prefs by lazy { getSharedPreferences("rushrisk.android.v1", MODE_PRIVATE) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        game = ArcadeView(this)
        setContentView(game)
        if (BuildConfig.DEBUG && intent.hasExtra("qualificationStage"))
            game.startQualification(intent.getIntExtra("qualificationStage",1),intent.getBooleanExtra("qualificationEndless",false))
        else playMusic("MenuLoop.wav")
    }
    fun playMusic(file: String) {
        music?.release(); music = null
        if (!prefs.getBoolean("music", false)) return
        try {
            val fd = assets.openFd("audio/$file")
            music = MediaPlayer().apply { setDataSource(fd.fileDescriptor,fd.startOffset,fd.length); isLooping = true; setVolume(.15f,.15f); prepare(); start() }
            fd.close()
        } catch (_: Exception) { music?.release(); music = null }
    }
    private fun pauseMusic() { music?.pause() }
    private fun resumeMusic() { if (prefs.getBoolean("music",false)) music?.start() }
    override fun onPause() { super.onPause(); game.pauseForBackground(); pauseMusic() }
    override fun onResume() { super.onResume(); if (::game.isInitialized && game.shouldMusicPlay()) resumeMusic() }
    override fun onDestroy() { music?.release(); super.onDestroy() }
    @Deprecated("Deprecated in Java") override fun onBackPressed() { game.back() }

    private inner class ArcadeView(context: Context) : View(context) {
        private val paint = Paint(3)
        private val cyan = Color.rgb(45,224,235)
        private val navy = Color.rgb(5,38,71)
        private val gold = Color.rgb(255,206,80)
        private val art = mutableMapOf<String,Bitmap>()
        private var screen = "home"
        private var engine: GameEngine? = null
        private var selectedLevel = 1
        private var lastFrame = 0L
        private var dragStartX = 0f
        private var catcherStartX = .5
        private var dragActive = false
        private var dragMoved = false
        private var endRecorded = false
        private var qualification = false
        private var lastQualificationCue = ""
        private val playGames = PlayGamesEvents(DeferredPlayGamesGateway())
        private val minimumTouch get() = 48f * resources.displayMetrics.density
        fun shouldMusicPlay() = !qualification && (screen != "game" || engine?.session?.phase == Phase.PLAYING)
        fun startQualification(level: Int,endless: Boolean) {
            if (!BuildConfig.DEBUG) return
            qualification=true
            selectedLevel=level.coerceIn(1,20)
            engine=GameEngine(GameSession(Level.get(selectedLevel),endless,999))
            screen="game"; endRecorded=false
            Log.i("RushRiskQualification","start stage=$selectedLevel endless=$endless")
        }
        private var musicEnabled get() = prefs.getBoolean("music",false)
            set(value) { prefs.edit().putBoolean("music",value).apply(); playMusic(if (screen == "game") "GameplayLoop.wav" else "MenuLoop.wav") }
        private var unlocked get() = prefs.getInt("unlocked",1).coerceIn(1,20)
            set(value) { prefs.edit().putInt("unlocked",value.coerceIn(1,20)).apply() }
        private val endlessUnlocked get() = prefs.getBoolean("completed20",false)
        init { isFocusable = true; requestFocus(); importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = "Rush or Risk game. Touch to move the catcher. Use Back to pause.";
            listOf("rushorriskhome","homescreen","backdrop","bossguy","records","arcadecatcher","arcadebirdbody","arcadebirdwing").forEach { name ->
            try { assets.open("art/$name.png").use { art[name] = BitmapFactory.decodeStream(it) } } catch (_: Exception) {}
        } }
        private fun fill(c: Canvas,color: Int) { c.drawColor(color) }
        private fun image(c: Canvas,name: String,x: Float,y: Float,w: Float,h: Float,alpha: Int = 255) {
            art[name]?.let { paint.alpha = alpha; c.drawBitmap(it,null,RectF(x,y,x+w,y+h),paint); paint.alpha = 255 }
        }
        private fun text(c: Canvas,s: String,x: Float,y: Float,size: Float,color: Int = Color.WHITE,center: Boolean = false,bold: Boolean = false) {
            paint.color = color; paint.textSize = size; paint.typeface = if (bold) Typeface.create("sans-serif",Typeface.BOLD) else Typeface.create("sans-serif",Typeface.NORMAL)
            paint.textAlign = if (center) Paint.Align.CENTER else Paint.Align.LEFT
            c.drawText(s,x,y,paint); paint.color = Color.WHITE
        }
        private fun box(c: Canvas,x: Float,y: Float,w: Float,h: Float,label: String,enabled: Boolean = true) {
            paint.color = if (enabled) navy else Color.rgb(40,53,65)
            c.drawRoundRect(RectF(x,y,x+w,y+h),12f,12f,paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = if (enabled) cyan else Color.GRAY
            c.drawRoundRect(RectF(x,y,x+w,y+h),12f,12f,paint); paint.style = Paint.Style.FILL
            val desired=(h*.36f).coerceIn(13f,32f)
            paint.typeface=Typeface.create("sans-serif",Typeface.BOLD); paint.textSize=desired
            val fit=min(desired,desired*(w-16f)/paint.measureText(label).coerceAtLeast(1f))
            text(c,label,x+w/2,y+h*.64f,fit.coerceAtLeast(12f),if (enabled) Color.WHITE else Color.LTGRAY,true,true)
        }
        private fun drawBirdWing(c: Canvas,scale: Float,anchorX: Float,anchorY: Float,width: Float,height: Float,angle: Float,alpha: Int) {
            c.save()
            c.rotate(angle,anchorX*scale,anchorY*scale)
            image(c,"arcadebirdwing",(anchorX-width*.18f)*scale,(anchorY-height*.45f)*scale,width*scale,height*scale,alpha)
            c.restore()
        }
        private fun drawBird(c: Canvas,e: GameEngine,w: Float,top: Float,arena: Float) {
            val scale=ArtworkMetrics.birdScale(w.toDouble(),arena.toDouble(),resources.displayMetrics.density.toDouble()).toFloat()
            val x=w*e.birdX.toFloat(); val y=top+arena*(1-e.birdY).toFloat()
            c.save(); c.translate(x,y); c.scale(if(e.birdSide<0) 1f else -1f,1f)
            val flap=sin(e.birdAnimationTime*2*PI/.24).toFloat()*25f
            drawBirdWing(c,scale,-10f,-5f,70f,46f,flap,184)
            image(c,"arcadebirdbody",-52f*scale,-35f*scale,104f*scale,70f*scale)
            drawBirdWing(c,scale,-8f,-2f,72f,48f,-flap,255)
            c.restore()
        }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat(); val h = height.toFloat()
            if (w <= 0 || h <= 0) return
            val now = System.nanoTime()
            val dt = if (lastFrame == 0L) 0.0 else ((now-lastFrame)/1e9).coerceIn(0.0,.1)
            lastFrame = now
            if (screen == "game") {
                val before = engine?.session?.caught ?: 0
                engine?.tick(dt)
                engine?.let { if (it.session.caught > before) playGames.onCatch(it.session,it) }
                if (qualification && engine?.hazardCue != lastQualificationCue) {
                    lastQualificationCue=engine?.hazardCue.orEmpty()
                    if(lastQualificationCue.isNotBlank()) Log.i("RushRiskQualification","stage=$selectedLevel hazard=$lastQualificationCue")
                }
                if (engine?.session?.phase in listOf(Phase.COMPLETE,Phase.GAME_OVER)) finishRun()
            }
            when (screen) {
                "home" -> drawHome(canvas,w,h)
                "levels" -> drawLevels(canvas,w,h)
                "game" -> drawGame(canvas,w,h)
            }
            postInvalidateDelayed(16)
        }
        private fun drawHome(c: Canvas,w: Float,h: Float) {
            fill(c,navy); image(c,"rushorriskhome",0f,0f,w,h,125)
            paint.color = 0xAA052647.toInt(); c.drawRect(0f,0f,w,h,paint)
            val compact = h < 420
            text(c,"RUSH OR RISK",w*.5f,h*.24f,(h*.105f).coerceIn(28f,66f),Color.WHITE,true,true)
            text(c,"Catch the records. Survive the chaos.",w*.5f,h*.34f,(h*.035f).coerceAtLeast(14f),cyan,true)
            val bw = min(w*.36f,h*.45f); val bh = max(minimumTouch,h*.07f)
            box(c,w*.5f-bw/2,h*.42f,bw,bh,"PLAY CAMPAIGN")
            box(c,w*.5f-bw/2,h*.42f+bh+12,bw,bh,"ENDLESS MODE",endlessUnlocked)
            box(c,w*.5f-bw/2,h*.42f+2*(bh+12),bw,bh,if (musicEnabled) "MUSIC ON" else "MUSIC OFF")
            if (!compact) text(c,"20 levels  •  Shield + Slow Motion  •  Bird, wind and quake",w*.5f,h*.92f,(h*.018f).coerceIn(15f,28f),Color.LTGRAY,true)
        }
        private fun drawLevels(c: Canvas,w: Float,h: Float) {
            fill(c,navy); image(c,"backdrop",0f,0f,w,h,105)
            paint.color = 0xC0052647.toInt(); c.drawRect(0f,0f,w,h,paint)
            text(c,"SELECT STAGE",w*.5f,h*.105f,(h*.05f).coerceIn(24f,64f),Color.WHITE,true,true)
            val cols = if (w/h > 1.7) 10 else 5
            val rows = 20/cols
            val gap = 8f
            val cellW = min((w-32f-(cols-1)*gap)/cols,h*.18f)
            val cellH = min((h*.52f-(rows-1)*gap)/rows,180f)
            val startX = (w-(cols*cellW+(cols-1)*gap))/2
            val startY = h*.25f
            for (n in 1..20) { val col=(n-1)%cols; val row=(n-1)/cols
                box(c,startX+col*(cellW+gap),startY+row*(cellH+gap),cellW,cellH,if (n<=unlocked) "${n}" else "LOCK",n<=unlocked)
            }
            val level=Level.get(selectedLevel)
            text(c,"Stage ${level.number} · ${level.theme} · ${if (level.objective==Objective.CATCHES) "Catch ${level.target}" else "Survive ${level.target}s"}",w*.5f,h*.90f,(h*.028f).coerceIn(17f,30f),Color.WHITE,true)
            box(c,8f,8f,minimumTouch,minimumTouch,"BACK")
        }
        private fun drawGame(c: Canvas,w: Float,h: Float) {
            val e=engine ?: return
            val s=e.session
            fill(c,navy); image(c,"backdrop",0f,0f,w,h,170)
            paint.color = 0x55052647; c.drawRect(0f,0f,w,h,paint)
            val hud = (h*.16f).coerceIn(60f,130f)
            paint.color = 0xDD052647.toInt(); c.drawRect(0f,0f,w,hud,paint)
            val font=(hud*.29f).coerceIn(15f,38f)
            text(c,"SCORE ${s.score}",12f,hud*.43f,font,Color.WHITE,bold=true)
            text(c,if (s.endless) "ENDLESS" else "STAGE ${s.level.number}",w*.5f,hud*.43f,font,cyan,true,true)
            text(c,if(qualification) "LIVES ∞" else "LIVES ${s.lives}",w-270f,hud*.43f,font,gold,bold=true)
            text(c,"COMBO ${s.streak}  x${s.multiplier}",12f,hud*.85f,font*.8f,gold)
            text(c,if (s.endless) "BEST ${prefs.getInt("endlessBest",0)}" else "${s.progress}/${s.level.target} ${if (s.level.objective==Objective.CATCHES) "CATCHES" else "SECONDS"}",w*.5f,hud*.85f,font*.8f,Color.WHITE,true)
            box(c,w-minimumTouch-10f,(hud-minimumTouch)/2,minimumTouch,minimumTouch,"II")
            val top = hud+10f; val bottom=h-14f; val arena=bottom-top
            if (qualification) text(c,"DEBUG QUALIFICATION",12f,h-18f,(h*.022f).coerceIn(12f,20f),Color.WHITE)
            e.arenaHeightPx = arena.toDouble()
            e.arenaWidthPx = w.toDouble()
            val density=resources.displayMetrics.density
            val unit=min(w,arena)
            val bossW=unit*.19f; e.bossHeightPx=bossW.toDouble(); e.pointPx=density.toDouble()
            val bossTop=top+bossW*.12f
            image(c,"bossguy",w*(e.boss+e.quake).toFloat()-bossW/2,bossTop,bossW,bossW)
            for (r in e.records) if(r.pending>0 && r.telegraphAge<.3) {
                val fraction=(r.telegraphAge/.3).toFloat()
                paint.color=if(r.fakeout) Color.rgb(255,80,190) else gold
                paint.alpha=((1-fraction)*255).toInt().coerceIn(0,255)
                paint.style=Paint.Style.STROKE; paint.strokeWidth=3f*density
                c.drawCircle(w*r.x.toFloat(),top+bossW*1.12f+18f*density,(13f+10.4f*fraction)*density,paint)
                paint.style=Paint.Style.FILL; paint.alpha=255
            }
            val recordSize=42f*density; e.recordSizePx=recordSize.toDouble()
            for (r in e.records) if (r.pending<=0) {
                val rx=w*r.x.toFloat(); val ry=top+arena*(1-r.y).toFloat()
                c.save(); c.rotate(Math.toDegrees(r.spin).toFloat(),rx,ry)
                image(c,"records",rx-recordSize/2,ry-recordSize/2,recordSize,recordSize)
                c.restore()
            }
            val catchW=min(154f*density,w*.23f); val catchH=max(24f*density,unit*.08f)
            e.catcherWidthPx=catchW.toDouble(); e.catcherHeightPx=catchH.toDouble()
            val catchBottom=bottom-catchH*.22f
            image(c,"arcadecatcher",w*e.catcher.toFloat()-catchW/2,catchBottom-catchH,catchW,catchH)
            if (s.shield) { paint.color=cyan; paint.style=Paint.Style.STROKE; paint.strokeWidth=3f; c.drawRoundRect(RectF(w*e.catcher.toFloat()-catchW/2,catchBottom-catchH,w*e.catcher.toFloat()+catchW/2,catchBottom),12f,12f,paint); paint.style=Paint.Style.FILL }
            if (e.birdX >= 0) drawBird(c,e,w,top,arena)
            if (e.hazardCue.isNotBlank()) text(c,e.hazardCue,w*.5f,h*.43f,24f,gold,true,true)
            if (s.powerCue.isNotBlank()) text(c,s.powerCue,w*.5f,h*.58f,21f,cyan,true,true)
            if (s.phase != Phase.PLAYING) {
                paint.color=0xDD052647.toInt(); c.drawRect(0f,0f,w,h,paint)
                val label=when(s.phase){Phase.PAUSED->"PAUSED";Phase.COMPLETE->"STAGE COMPLETE";Phase.GAME_OVER->"GAME OVER";else->"READY"}
                text(c,label,w*.5f,h*.38f,(h*.1f).coerceIn(29f,54f),cyan,true,true)
                text(c,"SCORE ${s.score}",w*.5f,h*.49f,22f,Color.WHITE,true)
                val bw=min(w*.27f,230f); val bh=max(minimumTouch,h*.09f)
                box(c,w*.5f-bw-8,h*.58f,bw,bh,if(s.phase==Phase.PAUSED) "RESUME" else if(s.phase==Phase.COMPLETE && s.level.number<20) "NEXT STAGE" else "RETRY")
                box(c,w*.5f+8,h*.58f,bw,bh,"MENU")
            }
        }
        private fun start(level: Int,endless: Boolean=false) { selectedLevel=level; engine=GameEngine(GameSession(Level.get(level),endless)); endRecorded=false; screen="game"; playMusic("GameplayLoop.wav") }
        private fun finishRun() {
            if (endRecorded) return
            endRecorded=true
            val s=engine?.session ?: return
            if (qualification) {
                Log.i("RushRiskQualification","finish stage=$selectedLevel phase=${s.phase} score=${s.score}")
                return
            }
            if (s.phase==Phase.COMPLETE) { unlocked=max(unlocked,min(20,s.level.number+1)); if (s.level.number==20) prefs.edit().putBoolean("completed20",true).apply() }
            var campaignTotal=prefs.getInt("campaignTotal",0)
            if (s.phase==Phase.COMPLETE && s.level.number==prefs.getInt("campaignNext",1)) {
                campaignTotal += s.score
                prefs.edit().putInt("campaignTotal",campaignTotal).putInt("campaignNext",s.level.number+1).apply()
            }
            playGames.onFinished(s,if (endlessUnlocked) 20 else unlocked-1,campaignTotal)
            if (s.endless) prefs.edit().putInt("endlessBest",max(prefs.getInt("endlessBest",0),s.score)).apply()
            else prefs.edit().putInt("stageBest",max(prefs.getInt("stageBest",0),s.score)).apply()
            prefs.edit().putInt("bestCombo",max(prefs.getInt("bestCombo",0),s.highestCombo)).apply()
        }
        fun pauseForBackground() { engine?.session?.pause(); invalidate() }
        fun back() {
            if (screen=="game") { engine?.session?.pause(); pauseMusic() }
            else if(screen=="levels") screen="home"
            else super@GameActivity.onBackPressed()
        }
        private fun virtualControls(): List<VirtualControl> {
            val w=width.toFloat(); val h=height.toFloat()
            if (w<=0 || h<=0) return emptyList()
            return when(screen) {
                "home" -> {
                    val bw=min(w*.36f,h*.45f); val bh=max(minimumTouch,h*.07f)
                    listOf("Play campaign","Endless mode","Toggle music").mapIndexed { i,label ->
                        val y=h*.42f+i*(bh+12)
                        VirtualControl(i+1,label,RectF(w*.5f-bw/2,y,w*.5f+bw/2,y+bh),i!=1 || endlessUnlocked)
                    }
                }
                "levels" -> {
                    val cols=if(w/h>1.7) 10 else 5; val rows=20/cols; val gap=8f
                    val cw=min((w-32f-(cols-1)*gap)/cols,h*.18f); val ch=min((h*.52f-(rows-1)*gap)/rows,180f)
                    val sx=(w-(cols*cw+(cols-1)*gap))/2; val sy=h*.25f
                    listOf(VirtualControl(7,"Back to menu",RectF(8f,8f,8f+minimumTouch,8f+minimumTouch)))+
                        (1..20).map { n ->
                            val col=(n-1)%cols; val row=(n-1)/cols; val x=sx+col*(cw+gap); val y=sy+row*(ch+gap)
                            val level=Level.get(n)
                            VirtualControl(100+n,"Stage $n, ${level.theme}, ${if(level.objective==Objective.CATCHES) "catch ${level.target}" else "survive ${level.target} seconds"}${if(n>unlocked) ", locked" else ""}",
                                RectF(x,y,x+cw,y+ch),n<=unlocked)
                        }
                }
                "game" -> {
                    val s=engine?.session ?: return emptyList()
                    if(s.phase==Phase.PLAYING) {
                        val hud=(h*.16f).coerceIn(60f,130f)
                        listOf(VirtualControl(4,"Pause game",RectF(w-minimumTouch-10f,(hud-minimumTouch)/2,w-10f,(hud+minimumTouch)/2)))
                    } else {
                        val bw=min(w*.27f,230f); val bh=max(minimumTouch,h*.09f); val y=h*.58f
                        listOf(VirtualControl(5,if(s.phase==Phase.PAUSED) "Resume game" else if(s.phase==Phase.COMPLETE && s.level.number<20) "Next stage" else "Retry stage",
                            RectF(w*.5f-bw-8,y,w*.5f-8,y+bh)),
                            VirtualControl(6,"Main menu",RectF(w*.5f+8,y,w*.5f+bw+8,y+bh)))
                    }
                }
                else -> emptyList()
            }
        }
        private val accessibilityNodes by lazy { object: AccessibilityNodeProvider() {
            override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
                if(virtualViewId==View.NO_ID) return AccessibilityNodeInfo.obtain().apply {
                    setSource(this@ArcadeView); setParent(this@ArcadeView.parent as View)
                    className="android.view.View"; packageName=context.packageName
                    contentDescription="Rush or Risk. ${if(screen=="game") "Touch and drag to move the catcher" else "Choose a control"}."
                    isVisibleToUser=true; isFocusable=true; isEnabled=true
                    setBoundsInParent(Rect(left,top,right,bottom))
                    val location=IntArray(2); getLocationOnScreen(location)
                    setBoundsInScreen(Rect(location[0],location[1],location[0]+width,location[1]+height))
                    virtualControls().forEach { addChild(this@ArcadeView,it.id) }
                }
                val control=virtualControls().firstOrNull { it.id==virtualViewId } ?: return null
                return AccessibilityNodeInfo.obtain().apply {
                    setSource(this@ArcadeView,control.id); setParent(this@ArcadeView)
                    packageName=context.packageName; className="android.widget.Button"
                    contentDescription=control.label; isEnabled=control.enabled; isClickable=control.enabled
                    isFocusable=true; isVisibleToUser=true
                    if(control.enabled) addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
                    val b=control.bounds
                    setBoundsInParent(Rect(b.left.toInt(),b.top.toInt(),b.right.toInt(),b.bottom.toInt()))
                    val location=IntArray(2); getLocationOnScreen(location)
                    setBoundsInScreen(Rect(b.left.toInt()+location[0],b.top.toInt()+location[1],b.right.toInt()+location[0],b.bottom.toInt()+location[1]))
                }
            }
            override fun performAction(virtualViewId: Int,action: Int,arguments: Bundle?): Boolean {
                val control=virtualControls().firstOrNull { it.id==virtualViewId && it.enabled } ?: return false
                if(action!=AccessibilityNodeInfo.ACTION_CLICK) return false
                val now=android.os.SystemClock.uptimeMillis()
                val tap=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,control.bounds.centerX(),control.bounds.centerY(),0)
                try { onTouchEvent(tap) } finally { tap.recycle() }
                return true
            }
        } }
        override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibilityNodes
        override fun performClick(): Boolean { super.performClick(); return true }
        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.action !in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL)) return true
            val x=event.x; val y=event.y; val w=width.toFloat(); val h=height.toFloat()
            if (screen=="home" && event.action==MotionEvent.ACTION_DOWN) {
                val bh=max(minimumTouch,h*.07f); val bw=min(w*.36f,h*.45f)
                if (x in w*.5f-bw/2..w*.5f+bw/2) {
                    if (y in h*.42f..h*.42f+bh) screen="levels"
                    else if (y in h*.42f+bh+12..h*.42f+2*bh+12 && endlessUnlocked) start(20,true)
                    else if (y in h*.42f+2*(bh+12)..h*.42f+3*bh+24) musicEnabled=!musicEnabled
                }
            } else if (screen=="levels" && event.action==MotionEvent.ACTION_DOWN) {
                if (x in 8f..8f+minimumTouch && y in 8f..8f+minimumTouch) screen="home" else {
                    val cols=if(w/h>1.7) 10 else 5; val rows=20/cols; val gap=8f
                    val cw=min((w-32f-(cols-1)*gap)/cols,h*.18f); val ch=min((h*.52f-(rows-1)*gap)/rows,180f)
                    val sx=(w-(cols*cw+(cols-1)*gap))/2; val sy=h*.25f
                    val col=((x-sx)/(cw+gap)).toInt(); val row=((y-sy)/(ch+gap)).toInt(); val n=row*cols+col+1
                    if (col in 0 until cols && row in 0 until rows && n in 1..unlocked &&
                        x in sx+col*(cw+gap)..sx+col*(cw+gap)+cw && y in sy+row*(ch+gap)..sy+row*(ch+gap)+ch) start(n)
                }
            } else if (screen=="game") {
                val s=engine?.session ?: return true
                if (s.phase==Phase.PLAYING) {
                    if (event.action==MotionEvent.ACTION_DOWN && x>=w-minimumTouch-10f && y <= max(minimumTouch,h*.16f)) { s.pause(); pauseMusic(); dragActive=false }
                    else if (event.action==MotionEvent.ACTION_DOWN && engine?.acceptingInput==true && y>h*.16f) {
                        dragStartX=x; catcherStartX=engine?.catcher ?: .5; dragActive=true; dragMoved=false
                    } else if (event.action==MotionEvent.ACTION_MOVE && dragActive) {
                        if (abs(x-dragStartX)>5f) dragMoved=true
                        engine?.dragTo(catcherStartX+(x-dragStartX)/w)
                    } else if (event.action==MotionEvent.ACTION_UP && dragActive) {
                        if (!dragMoved) engine?.move((x/w).toDouble())
                        dragActive=false
                    } else if (event.action==MotionEvent.ACTION_CANCEL) {
                        dragActive=false; s.pause(); pauseMusic()
                    }
                }
                else if (event.action==MotionEvent.ACTION_DOWN) {
                    val bw=min(w*.27f,230f)
                    if (y in h*.58f..h*.58f+max(minimumTouch,h*.09f)) {
                        if (x in w*.5f-bw-8..w*.5f-8) { if (s.phase==Phase.PAUSED) { s.resume(); resumeMusic() } else start(if (s.phase==Phase.COMPLETE && s.level.number<20) s.level.number+1 else s.level.number,s.endless) }
                        else if (x in w*.5f+8..w*.5f+bw+8) { screen="home"; playMusic("MenuLoop.wav") }
                    }
                }
            }
            if(event.action==MotionEvent.ACTION_DOWN) { performClick(); sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) }
            invalidate(); return true
        }
        override fun onKeyDown(keyCode: Int,event: android.view.KeyEvent): Boolean {
            if (screen=="game") {
                if (keyCode==android.view.KeyEvent.KEYCODE_DPAD_LEFT) { engine?.move((engine?.target ?: .5)-.08); return true }
                if (keyCode==android.view.KeyEvent.KEYCODE_DPAD_RIGHT) { engine?.move((engine?.target ?: .5)+.08); return true }
                if (keyCode==android.view.KeyEvent.KEYCODE_BUTTON_START || keyCode==android.view.KeyEvent.KEYCODE_SPACE) {
                    if(engine?.session?.phase==Phase.PLAYING) { engine?.session?.pause(); pauseMusic() }
                    else { engine?.session?.resume(); resumeMusic() }
                    return true
                }
            }
            return super.onKeyDown(keyCode,event)
        }
    }
}
