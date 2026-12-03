package peakride.windows

import java.awt.*
import java.awt.event.ActionEvent
import java.awt.event.ActionListener
import javax.swing.*
import kotlin.math.roundToInt

/** Standalone Windows Game Command Center UI; intentionally uses only JDK/Swing. */
class WindowsDashboard : JFrame("PeakRide — Game Command Center") {
    private val cpu = JLabel("18%")
    private val gpu = JLabel("32%")
    private val ram = JLabel("46%")
    private val temp = JLabel("39°C")
    private val fps = JLabel("144")
    private val session = JLabel("00:00:00")
    private var seconds = 0
    private var boosted = false

    init {
        defaultCloseOperation = EXIT_ON_CLOSE
        size = Dimension(1280, 760)
        minimumSize = Dimension(1000, 620)
        contentPane = buildRoot()
        setLocationRelativeTo(null)
        Timer(1000, ActionListener { tick() }).start()
    }

    private fun buildRoot(): JPanel {
        val root = JPanel(BorderLayout(16, 16)).apply { background = Color(0x090A0F); border = BorderFactory.createEmptyBorder(16,16,16,16) }
        root.add(sidebar(), BorderLayout.WEST)
        root.add(center(), BorderLayout.CENTER)
        root.add(rightPanel(), BorderLayout.EAST)
        return root
    }

    private fun sidebar(): JPanel = JPanel().apply {
        preferredSize = Dimension(210, 0); background = Color(0x0D0F16); layout = BoxLayout(this, BoxLayout.Y_AXIS)
        border = BorderFactory.createEmptyBorder(20, 14, 20, 14)
        add(label("P  PEAKRIDE", 24, Color(0xF6C15A))); add(Box.createVerticalStrut(6)); add(label("GAME BOOSTER & PERFORMANCE", 9, Color(0x777B8A)))
        add(Box.createVerticalStrut(28))
        listOf("⌂  Home", "🎮  Game Library", "ϟ  Performance", "◉  Game Turbo", "⚙  Tweaks", "☷  Settings").forEachIndexed { i, t ->
            val b = JButton(t).apply { alignmentX = Component.LEFT_ALIGNMENT; maximumSize = Dimension(Int.MAX_VALUE, 44); horizontalAlignment = SwingConstants.LEFT; foreground = if(i==0) Color(0xF6C15A) else Color(0xD5D8E2); background = if(i==0) Color(0x171A24) else Color(0x0D0F16); border = BorderFactory.createEmptyBorder(10,12,10,8); isFocusPainted=false }
            add(b); add(Box.createVerticalStrut(5))
        }
        add(Box.createVerticalGlue()); add(label("v1.1.0", 9, Color(0x555968)))
    }

    private fun center(): JPanel = JPanel(BorderLayout(12,12)).apply {
        background = Color(0x090A0F)
        val top = JPanel(BorderLayout()).apply { background = Color(0x090A0F); add(label("PLAY SMOOTHER  •  WIN BIGGER", 12, Color(0x8B8FA0)), BorderLayout.WEST); add(label("PRO • ACTIVE", 10, Color(0xF6C15A)), BorderLayout.EAST) }
        add(top, BorderLayout.NORTH)
        val body = JPanel(GridLayout(2, 1, 0, 12)).apply { background = Color(0x090A0F); add(boostPanel()); add(library()) }
        add(body, BorderLayout.CENTER)
    }

    private fun boostPanel(): JPanel = JPanel(BorderLayout(18,18)).apply {
        background = Color(0x0F1119); border = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color(0x343846)), BorderFactory.createEmptyBorder(22,22,22,22))
        val core = JButton("ϟ\nBOOST\n" + if(boosted) "ACTIVE" else "Tap to Optimize").apply { font = Font("SansSerif", Font.BOLD, 28); foreground = Color(0xF6C15A); background = Color(0x141722); border = BorderFactory.createLineBorder(Color(0xF6C15A), 2); isFocusPainted=false; preferredSize=Dimension(300,240); addActionListener { boosted=!boosted; text="ϟ\nBOOST\n" + if(boosted) "ACTIVE" else "Tap to Optimize" } }
        add(core, BorderLayout.WEST)
        val stats = JPanel(GridLayout(2,2,10,10)).apply { background = Color(0x0F1119); add(metric("FPS",fps)); add(metric("CPU",cpu)); add(metric("GPU",gpu)); add(metric("TEMP",temp)) }
        add(stats, BorderLayout.CENTER)
        add(metric("SESSION", session), BorderLayout.SOUTH)
    }

    private fun library(): JPanel = JPanel(BorderLayout(10,10)).apply {
        background = Color(0x0F1119); border = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color(0x343846)), BorderFactory.createEmptyBorder(14,14,14,14))
        add(label("GAME LIBRARY", 12, Color(0xF6C15A)), BorderLayout.NORTH)
        val games = JPanel(GridLayout(1,4,10,0)).apply { background = Color(0x0F1119) }
        listOf("Free Fire", "BGMI", "Genshin Impact", "Wuthering Waves").forEach { name -> games.add(JButton("🎮  $name\nLaunch ▶").apply { foreground=Color.WHITE; background=Color(0x171A24); border=BorderFactory.createLineBorder(Color(0x343846)); isFocusPainted=false }) }
        add(games, BorderLayout.CENTER)
    }

    private fun rightPanel(): JPanel = JPanel().apply {
        preferredSize=Dimension(270,0); background=Color(0x0D0F16); layout=BoxLayout(this,BoxLayout.Y_AXIS); border=BorderFactory.createEmptyBorder(18,14,18,14)
        add(label("GAMING MODE", 12, Color(0xF6C15A))); add(Box.createVerticalStrut(10))
        listOf("Balanced", "Performance", "Extreme", "Custom").forEach { add(JButton(it).apply { maximumSize=Dimension(Int.MAX_VALUE,42); alignmentX=Component.CENTER_ALIGNMENT; foreground=Color.WHITE; background=Color(0x171A24); isFocusPainted=false; border=BorderFactory.createEmptyBorder(10,10,10,10) }); add(Box.createVerticalStrut(7)) }
        add(Box.createVerticalStrut(20)); add(label("PERFORMANCE TWEAKS", 11, Color(0xF6C15A)))
        listOf("CPU Optimization", "RAM Cleanup", "High Refresh Rate", "Touch Response", "Do Not Disturb").forEach { name -> add(JCheckBox(name, true).apply { foreground=Color(0xD5D8E2); background=Color(0x0D0F16); alignmentX=Component.LEFT_ALIGNMENT }) }
        add(Box.createVerticalGlue()); add(label("Thermal protection: ALWAYS ON", 9, Color(0x8BD5A4)))
    }

    private fun metric(name:String, value:JLabel): JPanel = JPanel(BorderLayout()).apply { background=Color(0x141722); border=BorderFactory.createEmptyBorder(12,12,12,12); add(label(name,8,Color(0x777B8A)),BorderLayout.NORTH); value.font=Font("SansSerif",Font.BOLD,22); value.foreground=Color(0xF4F5F8); add(value,BorderLayout.CENTER) }
    private fun label(text:String,size:Int,color:Color)=JLabel(text).apply { font=Font("SansSerif",Font.BOLD,size); foreground=color }
    private fun tick(){ seconds++; session.text=String.format("%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60) }
}
