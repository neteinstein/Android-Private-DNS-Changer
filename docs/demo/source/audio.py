import numpy as np, wave
sr=44100; D=22.0; n=int(sr*D); L=np.zeros(n); beat=0.5
def add(t,x,g=1.0):
    i=int(t*sr); x=x[:max(0,n-i)]; L[i:i+len(x)]+=x*g
def tt(d): return np.arange(int(sr*d))/sr
def kick(): t=tt(.3); return np.sin(2*np.pi*(45*t+90*np.exp(-t*30)/30*30*0+ (110*(1-np.exp(-t*25))/25)*0 ))*0+np.sin(2*np.pi*(50*t+ 4*(1-np.exp(-t*40))*20))*np.exp(-t*12)
def hat(): t=tt(.06); return np.random.default_rng(1).standard_normal(len(t))*np.exp(-t*90)*.4
def note(f,d,v=1): t=tt(d); e=np.minimum(1,t/.01)*np.exp(-t*3.5); return (np.sin(2*np.pi*f*t)+.3*np.sin(4*np.pi*f*t))*e*v
def pad(f,d): t=tt(d); e=np.minimum(1,t/.4)*np.minimum(1,(d-t)/.5); return (np.sin(2*np.pi*f*t)+np.sin(2*np.pi*f*1.003*t))*.5*e
def click(f=1800): t=tt(.08); return np.sin(2*np.pi*f*t)*np.exp(-t*60)
def key(): t=tt(.03); return np.random.default_rng(2).standard_normal(len(t))*np.exp(-t*160)
nb=int(D/beat)
# chord prog (Am F C G), 2s each, A minor key
roots=[110,87.31,130.81,98]; chords=[[220,261.63,329.63],[174.61,220,261.63],[261.63,329.63,392],[196,246.94,293.66]]
for bar in range(11):
    t0=bar*2.0; c=bar%4
    for f in chords[c]: add(t0,pad(f,2.2),.10)
    for k in range(4):
        add(t0+k*beat,note(roots[c],.45,1),.35)
    for k,m in enumerate([0,2,3,5,4,3,2,0][:4]): pass
# melody pentatonic arps on 8ths
pent=[440,523.25,587.33,659.25,783.99]
seq=[0,2,1,3,2,4,3,1]
for i in range(int(D/.25)):
    if 4<=i*.25<21 and i%2==0 or (i*.25>=9.5 and i%1==0 and i*.25<19.5):
        add(i*.25,note(pent[seq[i%8]],.3),.07)
# drums from 3s, kick on beats, hats offbeats
for b in range(nb):
    t=b*beat
    if t>=3: add(t,kick(),.55)
    if t>=3: add(t+beat/2,hat(),.12)
# hook riser 0-3: filtered noise swell
t=tt(3); add(0,np.random.default_rng(3).standard_normal(len(t))*np.minimum(1,t/3)**2*.05)
# typing ticks (match 3.8-7.3s)
for i in range(0,90,2): add(3.8+i*(3.5/len(range(95))),key(),.08)
# taps/clicks: s3 taps at 10.6, 12.6; s4 at 16.8, 17.6; transitions on beats
for t in [10.6,12.6,16.8,17.6,8.1]: add(t,click(1500),.25)
for t in [3,9.5,16,19.5]: add(t,note(110,.6,1),.5)
# outro final chord
for f in [220,329.63,440]: add(19.5,pad(f,2.5),.12)
L=np.tanh(L*1.1); L/=max(abs(L))/.9
L[:int(.01*sr)]*=np.linspace(0,1,int(.01*sr)); L[-int(1*sr):]*=np.linspace(1,0,int(1*sr))
w=wave.open('audio.wav','w');w.setnchannels(1);w.setsampwidth(2);w.setframerate(sr);w.writeframes((L*32767).astype('<i2').tobytes());w.close()
