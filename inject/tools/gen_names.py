"""Writes names.properties: the obfuscated owner, name and descriptor of each method the agent patches."""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from names import Mappings

m = Mappings(sys.argv[1])
C = 'net.minecraft.client.'
TARGETS = [
    ('Minecraft', C + 'Minecraft', 'tick', []),
    ('Minecraft', C + 'Minecraft', 'startAttack', []),
    ('GameRenderer', C + 'renderer.GameRenderer', 'render', [C + 'DeltaTracker', 'boolean']),
    ('MultiPlayerGameMode', C + 'multiplayer.MultiPlayerGameMode', 'useItemOn',
     [C + 'player.LocalPlayer', 'net.minecraft.world.InteractionHand', 'net.minecraft.world.phys.BlockHitResult']),
    ('MultiPlayerGameMode', C + 'multiplayer.MultiPlayerGameMode', 'useItem',
     ['net.minecraft.world.entity.player.Player', 'net.minecraft.world.InteractionHand']),
    ('ClientLevel', C + 'multiplayer.ClientLevel', 'addEntity', ['net.minecraft.world.entity.Entity']),
    ('ClientPacketListener', C + 'multiplayer.ClientPacketListener', 'handleEntityEvent', ['net.minecraft.network.protocol.game.ClientboundEntityEventPacket']),
    ('ChatListener', C + 'multiplayer.chat.ChatListener', 'handleSystemMessage', ['net.minecraft.network.chat.Component', 'boolean']),
    ('ToastManager', C + 'gui.components.toasts.ToastManager', 'render', [C + 'gui.GuiGraphics']),
    ('KeyboardHandler', C + 'KeyboardHandler', 'keyPress', ['long', 'int', C + 'input.KeyEvent']),
]
version = sys.argv[3] if len(sys.argv) > 3 else '1.21.11'
if version in ('1.21.4', '1.21.8'):
    TARGETS[-1] = ('KeyboardHandler', C + 'KeyboardHandler', 'keyPress', ['long', 'int', 'int', 'int', 'int'])

if version == '1.21.11':
    # The light modules: after the world is drawn, the sky, a totem going off, the item on the cursor
    TARGETS += [
        ('GameRenderer', C + 'renderer.GameRenderer', 'getFov', [C + 'Camera', 'float', 'boolean']),
        ('LevelRenderer', C + 'renderer.LevelRenderer', 'addSkyPass', ['com.mojang.blaze3d.framegraph.FrameGraphBuilder', C + 'Camera', 'com.mojang.blaze3d.buffers.GpuBufferSlice']),
        ('AbstractContainerScreen', C + 'gui.screens.inventory.AbstractContainerScreen', 'renderCarriedItem', [C + 'gui.GuiGraphics', 'int', 'int']),
        ('ParticleUtils', 'net.minecraft.util.ParticleUtils', 'spawnSmashAttackParticles', ['net.minecraft.world.level.LevelAccessor', 'net.minecraft.core.BlockPos', 'int']),
    ]

out = {}
for key, owner, name, args in TARGETS:
    out[key] = m.cls(owner).replace('.', '/')
    out['%s.%s' % (key, name)], out['%s.%s.desc' % (key, name)] = m.method(owner, name, args)

if version == '1.21.11':
    # Break Grow: how far along the player's own mining is, and what the server has said of others'
    for name in ('destroyBlockPos', 'destroyProgress'):
        out['MultiPlayerGameMode.' + name] = m.field(C + 'multiplayer.MultiPlayerGameMode', name)[0]
    out['LevelRenderer.destroyingBlocks'] = m.field(C + 'renderer.LevelRenderer', 'destroyingBlocks')[0]

# Fields read by reflection because the game keeps them private
if version != '1.21.4':
    out['GuiGraphics'] = m.cls(C + 'gui.GuiGraphics').replace('.', '/')
    out['GuiGraphics.guiRenderState'] = m.field(C + 'gui.GuiGraphics', 'guiRenderState')[0]

# The slot under the mouse in an inventory screen (protected)
out['AbstractContainerScreen'] = m.cls(C + 'gui.screens.inventory.AbstractContainerScreen').replace('.', '/')
out['AbstractContainerScreen.hoveredSlot'] = m.field(C + 'gui.screens.inventory.AbstractContainerScreen', 'hoveredSlot')[0]

# The game's own handler for a mouse move, called directly so a cursor move is heard of on every system
out['MouseHandler'] = m.cls(C + 'MouseHandler').replace('.', '/')
out['MouseHandler.onMove'], out['MouseHandler.onMove.desc'] = m.method(C + 'MouseHandler', 'onMove', ['long', 'double', 'double'])

os.makedirs(os.path.dirname(sys.argv[2]), exist_ok=True)
with open(sys.argv[2], 'w') as f:
    f.write(''.join('%s=%s\n' % kv for kv in sorted(out.items())))
