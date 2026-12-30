"""Clockwork armature cues common to the Forge model, handbook and frame inspector.
Values are joint offsets from the bind pose, in degrees. Linear travel is in rig
texels. Coincident poses on adjacent beats let the escapement catch and release.
The blade is never keyframed. Its tip and edges follow the knuckles exactly.
"""

def clip(times, joints):
    assert times[0]==0 and all(a<b for a,b in zip(times,times[1:]))
    for k,values in joints.items():
        assert len(values)==len(times) and values[0]==values[-1]==0,k
    return dict(times=times,joints=joints)

def swordplay(role):
    if role=='cursed_soldier':
        return {
            'cut':clip([0,2,3,4,7,9,13,14,17],{
                'armR.rx':    [0,-65,-92,-92,-31,-31,-15,-15,0],
                'armR.rz':    [0,-11,-17,-17,-17,-17, -8, -8,0],
                'forearmR.rx':[0, 12, 31, 31, 49, 49, 16, 16,0],
                'fistR.rx':   [0,  1, 21, 21, 64, 64, 30, 30,0],
                'chest.ry':   [0,  6, 12, 12,-15,-15, -3, -3,0],
                'armL.rx':    [0,  8, 10, 10,  6,  6,  0,  0,0],
            }),
            'guard':clip([0,1,3,6,9],{
                'armL.rx':[0,-25,-25,-8,0],
                'armL.ry':[0, 17, 17, 4,0],
                'shield.rx':[0,24,24,8,0],
            })
        }
    if role!='ominous_knight':return {}
    return {
        # Raise on ascent. Hold directly over the right shoulder, then strike
        # through a vertical plane in the final five ticks of the 20-tick arc.
        'leap':clip([0,4,5,9,14,16,18.5,20,23,27,28,32],{
            'armR.rx':    [0,-67,-67,-132,-132,-128,-63,-47,-47,-20,-20,0],
            'armR.rz':    [0, -3, -3,   5,   5,   5,  5,  5,  5,  2,  2,0],
            'forearmR.rx':[0,  4,  4,  27,  27,  39, 45, 50, 50, 22, 22,0],
            'fistR.rx':   [0,  2,  2,  13,  13,  21, 56, 67, 67, 32, 32,0],
            'chest.rx':   [0, -6, -6, -11, -11,  -6,  9, 12, 12,  3,  3,0],
            'chest.y':    [0,  0,  0,   0,   0,   0,  4,  4,  4,  1,  1,0],
            'chest.ry':   [0, -4, -4, -15, -15, -15,-15,-15,-15, -6, -6,0],
            'head.rx':    [0, 12, 12,  20,  20,  15,  5, -4, -4, -4, -4,0],
            'armL.rx':    [0,-16,-16, -25, -25, -12, 18, 19, 19,  6,  6,0],
            'armL.rz':    [0,-12,-12, -16, -16, -12,-11,-11,-11, -4, -4,0],
            'mount.rx':   [0,-11,-11,  -5,   5,   7,  0,  1, .6,  0,  0,0],
            'mount.y':    [0,  0,  0,   0,   0,   0,  0, .6, .4,  0,  0,0],
            'foreR.rx':   [0,-37,-37, -49, -30, -19,  1,  9,  9,  2,  2,0],
            'foreL.rx':   [0,-43,-43, -54, -37, -22, -2,  6,  6,  1,  1,0],
            'kneeR.rx':   [0, 58, 58,  77,  68,  44,  0,-12,-12, -3, -3,0],
            'kneeL.rx':   [0, 48, 48,  72,  59,  39,  0, -9, -9, -2, -2,0],
            'hindR.rx':   [0, 25, 25,  29,   6,   4,  0, -6, -6, -1, -1,0],
            'hindL.rx':   [0, 32, 32,  36,  11,   6,  0, -9, -9, -3, -3,0],
            'hockR.rx':   [0,-13,-13, -38, -41, -21,  0, 10, 10,  2,  2,0],
            'hockL.rx':   [0, -8, -8, -31, -38, -19,  0, 12, 12,  4,  4,0],
            # The fetlock cylinders take up the body's drop at contact. Keep
            # the iron shoes on the floor while the saddle follows through.
            'shoeR.y':    [0,  0,  0,   0,   0,   0,  0,-.63,-.38,-.04,-.04,0],
            'shoeL.y':    [0,  0,  0,   0,   0,   0,  0,-.81,-.55,-.06,-.06,0],
            'rearShoeR.y':[0,  0,  0,   0,   0,   0,  0,-1.16,-1.09,-.22,-.22,0],
            'rearShoeL.y':[0,  0,  0,   0,   0,   0,  0,-1.14,-1.03,-.33,-.33,0],
            'tail.rx':    [0,  8,  8,   4,   9,  12,  7, -9,-11,  3,  3,0],
            'tailMid.rx': [0,  2,  2,  12,   7,   8, 13,  6,-10,  2,  2,0],
            'tailTip.rx': [0, -4, -4,   5,  10,   4,  9, 11, -7, -4, -4,0],
            'cape.rx':    [0, 12, 12,  28,  39,  42, 24,  9,  4,  1,  1,0]
        }),
        # Rotate the whole arm into an inclined plane before accelerating from
        # the outside of the sword arm to the far shoulder. The forearm extends
        # during the draw. Keep the guard tangent to the cut all the way through.
        'cut':clip([0,2,3,4,6,8,10,13,14,17],{
            'armR.rx':    [0,-67,-117,-117,-79,-39,-39,-19,-19,0],
            'armR.rz':    [0,-29, -57, -57,-57,-57,-57,-24,-24,0],
            'forearmR.rx':[0, 12,  30,  30, 41, 47, 47, 24, 24,0],
            'fistR.rx':   [0,  8,  23,  23, 51, 72, 72, 31, 31,0],
            'chest.ry':   [0,  9,  19,  19, -5,-27,-27, -8, -8,0],
            'chest.rx':   [0, -4,  -6,  -6,  3,  6,  6,  2,  2,0],
            'head.ry':    [0, -6, -15, -15,  0, 19, 19,  6,  6,0],
            'armL.rx':    [0,-10, -16, -16,  1, 16, 16,  8,  8,0],
            'armL.rz':    [0, -4, -14, -14,-13,-10,-10, -2, -2,0],
        })
    }
