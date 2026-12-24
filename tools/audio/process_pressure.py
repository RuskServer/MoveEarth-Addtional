"""Generate flight pressure effects from the local CC0 workshop and impact assets."""
from pathlib import Path
import numpy as np
import scipy.signal as sig
import soundfile as sf

root = Path(__file__).resolve().parents[2]
out = root / 'src/main/resources/assets/moveearth_addtional/sounds/flight'
rate = 48000
rng = np.random.default_rng(514)

def read(path):
    x, sr = sf.read(path, always_2d=True)
    assert sr == rate
    return x.mean(axis=1)

def band(x, lo, hi):
    y = sig.sosfilt(sig.butter(3, [lo, hi], fs=rate, btype='band', output='sos'), x)
    return y / y.std()

src = read(out / 'impact/explosion_core.ogg')
t = np.arange(rate * 3) / rate

def pulse(offset, speed, lo, hi):
    time = t - offset
    return np.interp(time * speed * rate, np.arange(len(src)), band(src, lo, hi),
                     left=0, right=0) * np.exp(-np.maximum(0, time) * 2)

wave = (.107*pulse(.03,.69,30,170) + .049*pulse(0,1.6,155,5900)
        + .047*pulse(.135,1,46,860) + .019*pulse(.27,.54,60,850))
sf.write(out/'pressure_wave.ogg', .84*np.tanh(wave*1.83), rate)

air = read(root/'.local-tools/workshop-cc0/398077.mp3')
t = np.arange(rate * 6) / rate
w = np.interp(rate*(.06+.6*t), np.arange(len(air)), air)
wind = (.028*band(w,70,750)+.013*band(w,1400,7200)+.024*band(rng.normal(size=t.size),160,1950)
        + .032*band(rng.normal(size=t.size),35,140))*(1+.11*np.sin(t*19))
fade = np.linspace(0,np.pi/2,rate)
wind[:rate] = wind[-rate:]*np.cos(fade)+wind[:rate]*np.sin(fade)
sf.write(out/'pressure_wind.ogg', .85*np.tanh(wind[:-rate]*2.7), rate)
