'use client';

import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { z } from 'zod';
import { toast } from 'sonner';
import { Mail, Phone, MapPin, Send, CheckCircle } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import apiClient from '@/lib/api/client';

const schema = z.object({
  name: z.string().min(2, 'Name is required'),
  email: z.string().email('Invalid email'),
  subject: z.string().min(3, 'Subject is required'),
  message: z.string().min(10, 'Message must be at least 10 characters'),
});
type FormData = z.infer<typeof schema>;

const contact = [
  { icon: Mail, label: 'Email', value: 'support@marketwave.com', href: 'mailto:support@marketwave.com' },
  { icon: Phone, label: 'Phone', value: '+94 11 234 5678', href: 'tel:+94112345678' },
  { icon: MapPin, label: 'Address', value: 'Colombo 03, Sri Lanka', href: '#' },
];

export default function ContactPage() {
  const [sent, setSent] = useState(false);
  const { register, handleSubmit, formState: { errors, isSubmitting } } = useForm<FormData>({ resolver: zodResolver(schema) });

  async function onSubmit(data: FormData) {
    try {
      await apiClient.post('/support/tickets', data);
      setSent(true);
    } catch {
      toast.error('Failed to send message. Please try again or email us directly.');
    }
  }

  return (
    <div className="container py-16">
      <div className="max-w-4xl mx-auto">
        <div className="text-center mb-12">
          <h1 className="heading-section mb-3">Contact & Support</h1>
          <p className="text-[#6b7280] text-sm">Have a question or need help? We&apos;re here for you.</p>
        </div>

        <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
          {/* Contact info */}
          <div className="space-y-4">
            {contact.map((c) => (
              <a key={c.label} href={c.href} className="glass-card p-5 flex items-center gap-4 hover:shadow-lg transition-all block">
                <div className="w-10 h-10 rounded-xl bg-[#e8f0fe] flex items-center justify-center shrink-0">
                  <c.icon className="w-5 h-5 text-[#1a56db]" />
                </div>
                <div>
                  <p className="text-xs text-[#9ca3af] uppercase tracking-wide">{c.label}</p>
                  <p className="text-sm font-medium text-[#0f172a]">{c.value}</p>
                </div>
              </a>
            ))}
            <div className="glass-card p-5">
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Response Time</p>
              <p className="text-sm text-[#0f172a]">We reply within <span className="font-semibold text-[#1a56db]">24 hours</span> on business days.</p>
            </div>
          </div>

          {/* Form */}
          <div className="lg:col-span-2 glass-card p-6">
            {sent ? (
              <div className="flex flex-col items-center justify-center py-12 text-center">
                <CheckCircle className="w-12 h-12 text-[#059669] mb-3" />
                <h3 className="text-base font-semibold text-[#0f172a] mb-1">Message sent!</h3>
                <p className="text-sm text-[#6b7280]">We&apos;ll get back to you within 24 hours.</p>
              </div>
            ) : (
              <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
                <div className="grid grid-cols-2 gap-3">
                  <div>
                    <Label required>Name</Label>
                    <Input placeholder="John Doe" {...register('name')} error={errors.name?.message} className="mt-1.5" />
                  </div>
                  <div>
                    <Label required>Email</Label>
                    <Input type="email" placeholder="you@example.com" {...register('email')} error={errors.email?.message} className="mt-1.5" />
                  </div>
                </div>
                <div>
                  <Label required>Subject</Label>
                  <Input placeholder="How can we help?" {...register('subject')} error={errors.subject?.message} className="mt-1.5" />
                </div>
                <div>
                  <Label required>Message</Label>
                  <Textarea placeholder="Describe your issue or question..." {...register('message')} error={errors.message?.message} rows={5} className="mt-1.5" />
                </div>
                <Button type="submit" loading={isSubmitting} className="w-full">
                  <Send className="w-4 h-4" />
                  Send Message
                </Button>
              </form>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
