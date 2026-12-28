"""Offline sound design. Requires Python 3, NumPy and SciPy only for regeneration."""
from pathlib import Path
import numpy as np
from scipy.signal import butter, sosfilt
from scipy.io.wavfile import write

root=Path('app/src/main/res/raw')
root.mkdir(exist_ok=True)
rng=np.random.default_rng(915)
rate=24000
tau=2*np.pi

def band(samples, lo, hi):
    return sosfilt(butter(2,[lo,hi],fs=rate,btype='bandpass',output='sos'),samples)

def noise(t,lo,hi):
    x=band(rng.standard_normal(len(t)),lo,hi)
    return x/np.std(x)

def pulse(t,start,width):
    return np.exp(-((t-start)/width)**2)

def output(name,signal,target,loop=False):
    if loop:
        theta=np.linspace(0,np.pi/2,rate)
        signal[:rate]=signal[-rate:]*np.cos(theta)+signal[:rate]*np.sin(theta)
        signal=signal[:-rate]
    rms=np.sqrt(np.mean(signal**2))
    y=np.tanh(signal*target/rms)
    write(root/(name+'.wav'),rate,np.round(y*32766).astype('<i2'))

# Paper slips, flexes under tension, then taps against the block. Each small
# snap has its own excitation and a decaying, slightly detuned resonance.
for j,name in enumerate(('paper','paper_two','paper_three')):
    t=np.arange(int(rate*(.50+.03*j)))/rate
    t=t*.50/t[-1]
    slip=noise(t,2400,8300)*pulse(t,.049,.019)*.12
    flutter=noise(t,620,3500)*(.55+.23*np.sin(tau*(11*t+15*t*t)))
    body=noise(t,150,780)*.52
    snaps=np.zeros_like(t)
    for _ in range(104):
        u=t-rng.uniform(.024,.351)
        a=rng.uniform(.04,.61)*np.exp(-np.maximum(u,0)*rng.uniform(280,1540))*(u>0)
        snaps+=a*np.sin(tau*u*rng.uniform(1350,6800))
    sheet=(flutter+body+snaps*2.4)*pulse(t,.197,.102)
    land=(noise(t,130,540)+.46*noise(t,1300,5000))*pulse(t,.329,.021)*.66
    tail=noise(t,520,2500)*pulse(t,.385,.039)*.16
    output(name,(slip+sheet+land+tail)*np.minimum(1,t*110)*np.minimum(1,(.5-t)*80),.145)

t=np.arange(15*rate)/rate
room=noise(t,38,220)+.21*noise(t,260,1500)
output('room',room,.036,True)
output('leaves',room+noise(t,900,7200)*np.maximum(np.sin(2.3*t)*np.cos(1.7*t),0)**3,.046,True)
rain=.51*room+.39*noise(t,450,3100)+.25*noise(t,2000,7700)
for _ in range(2400):
    start=rng.integers(0,len(t)-2600)
    u=t[:2600]
    freq=rng.uniform(510,3800)
    click=np.sin(tau*freq*u*(1+u*2.4))*np.exp(-u*rng.uniform(65,490))
    rain[start:start+len(u)]+=click*rng.uniform(.04,1.5)
output('rain',rain,.082,True)

# Indistinct, non-verbal crowd murmur: formant-filtered harmonic pulses.
cafe=.4*room+.12*noise(t,410,1900)
for speaker in range(10):
    pitch=rng.uniform(95,210)
    phase=tau*np.cumsum(pitch*(1+.08*np.sin(tau*t*rng.uniform(.31,1.1))+.025*np.sin(t*17+speaker)))/rate
    vowel=sum(np.sin(phase*h)/h**.74 for h in range(1,14))
    gaps=np.maximum(0,np.sin(tau*t*rng.uniform(.2,.6)+speaker))
    rhythm=(.55+.45*np.sin(t*rng.uniform(14,26)+speaker))
    cafe+=gaps*rhythm*(band(vowel,330,880)+.56*band(vowel,1080,2000))
for sec in [1.3,3.8,3.94,8.5,11.3,11.39]:
    u=t-sec
    cafe+=.46*(u>0)*np.exp(-np.maximum(0,u)*20)*(np.sin(1830*tau*u)+.54*np.sin(3047*tau*u))
output('cafe',cafe,.061,True)
